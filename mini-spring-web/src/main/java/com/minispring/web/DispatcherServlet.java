package com.minispring.web;

import com.minispring.web.annotation.ResponseStatus;
import com.minispring.web.resolver.HandlerMethodArgumentResolver;
import com.minispring.web.resolver.PathVariableArgumentResolver;
import com.minispring.web.resolver.RequestArgumentResolver;
import com.minispring.web.resolver.RequestParamArgumentResolver;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Parameter;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 모든 요청이 지나는 <b>단일 진입점</b>. Spring MVC {@code DispatcherServlet.doDispatch()}의 축소판.
 *
 * <h2>프론트 컨트롤러 패턴</h2>
 * 경로마다 진입점이 따로 있는 구조(옛 서블릿 방식)와 달리, 모든 요청이 여기 한 곳을 지난다.
 * 그래서 공통 처리(로깅·인증·예외 변환)를 한 자리에 둘 수 있다.
 * 이름 그대로 <b>받아서 나눠주는 것</b>이 전부다.
 *
 * <h2>처리 흐름</h2>
 * <pre>
 * 요청
 *   → HandlerMapping 조회
 *   → 없으면: 경로 자체가 없으면 404, 경로는 있는데 메서드가 다르면 405
 *   → 인자 바인딩
 *   → 리플렉션 invoke
 *   → 반환값을 응답으로 변환
 * </pre>
 *
 * <h2>이름에 대하여 — 서블릿이 아니어도 된다</h2>
 * 이름은 스프린트 계획서(4장 시스템 아키텍처, 7/15 항목)의 표기를 따라
 * {@code DispatcherServlet}으로 지었다. <b>다만 이 클래스는 서블릿이 아니다.</b>
 * Servlet API를 쓰지 않고 JDK 내장 {@code HttpServer} 위에 올라간다.
 *
 * <p>그리고 그래도 상관없다는 것이 이 프로젝트에서 배운 것 중 하나다. 이 클래스는
 * HTTP 구현을 전혀 모른다 — {@link HttpRequest}를 받아 {@link HttpResponse}를 돌려주는
 * 순수 함수에 가깝다. 요청을 받아 핸들러를 찾고 인자를 채워 호출하는 구조는
 * 서블릿이든 {@code HttpHandler}든 Netty든 똑같다.
 * 실제로 Spring도 서블릿을 쓰지 않는 WebFlux에서는 같은 역할의 클래스를
 * {@code DispatcherHandler}라고 부른다.
 */
public class DispatcherServlet {

    private final HandlerMapping handlerMapping;
    private final ExceptionHandlerRegistry exceptionHandlers;
    private final List<HandlerMethodArgumentResolver> argumentResolvers;

    public DispatcherServlet(HandlerMapping handlerMapping) {
        this(handlerMapping, new ExceptionHandlerRegistry(), defaultResolvers());
    }

    public DispatcherServlet(HandlerMapping handlerMapping,
                             ExceptionHandlerRegistry exceptionHandlers) {
        this(handlerMapping, exceptionHandlers, defaultResolvers());
    }

    public DispatcherServlet(HandlerMapping handlerMapping,
                             ExceptionHandlerRegistry exceptionHandlers,
                             List<HandlerMethodArgumentResolver> argumentResolvers) {
        this.handlerMapping = handlerMapping;
        this.exceptionHandlers = exceptionHandlers;
        this.argumentResolvers = List.copyOf(argumentResolvers);
    }

    /**
     * 기본 리졸버 목록. 순서가 곧 우선순위이므로 <b>더 구체적인 조건이 앞</b>에 온다.
     * <p>
     * 새 바인딩 방식을 추가하려면 이 목록에 넣기만 하면 된다 — 디스패처는 바뀌지 않는다.
     */
    private static List<HandlerMethodArgumentResolver> defaultResolvers() {
        return List.of(
                new PathVariableArgumentResolver(),
                new RequestParamArgumentResolver(),
                new RequestArgumentResolver());
    }

    public HttpResponse dispatch(HttpRequest request) {
        Optional<HandlerMatch> match = handlerMapping.find(request.getMethod(), request.getPath());
        if (match.isEmpty()) {
            return handleNoMatch(request);
        }

        try {
            return invokeAndConvert(match.get(), request);
        } catch (InvocationTargetException e) {
            // 리플렉션 호출은 대상이 던진 예외를 한 겹 감싼다.
            // 벗기지 않으면 @ExceptionHandler(IllegalArgumentException.class)가
            // 영원히 매칭되지 않는다 — 실제로 보이는 건 InvocationTargetException이니까.
            return handleException(e.getCause(), match.get(), request);
        } catch (RuntimeException | IllegalAccessException e) {
            return handleException(e, match.get(), request);
        }
    }

    /**
     * 예외를 응답으로 바꾼다. {@code @ExceptionHandler} → 내장 규칙 → 500 순으로 내려간다.
     */
    private HttpResponse handleException(Throwable exception, HandlerMatch match,
                                         HttpRequest request) {
        Object controller = match.getHandlerMethod().getBean();

        Optional<HandlerMethod> handler = exceptionHandlers.find(controller, exception);
        if (handler.isPresent()) {
            try {
                return invokeExceptionHandler(handler.get(), match, request, exception);
            } catch (InvocationTargetException e) {
                // 예외 핸들러가 또 던졌다. 여기서 더 위임하면 무한 루프가 된다.
                return serverError(e.getCause());
            } catch (RuntimeException | IllegalAccessException e) {
                return serverError(e);
            }
        }

        // 내장 규칙: 바인딩 단계에서 난 클라이언트 오류는 400.
        if (exception instanceof BadRequestException) {
            return HttpResponse.of(HttpStatus.BAD_REQUEST, exception.getMessage());
        }
        return serverError(exception);
    }

    private HttpResponse invokeExceptionHandler(HandlerMethod handlerMethod, HandlerMatch match,
                                                HttpRequest request, Throwable exception)
            throws InvocationTargetException, IllegalAccessException {
        RequestContext context = new RequestContext(request, match.getPathVariables());
        Parameter[] parameters = handlerMethod.getMethod().getParameters();
        Object[] arguments = new Object[parameters.length];

        for (int i = 0; i < parameters.length; i++) {
            Parameter parameter = parameters[i];
            // 예외 자체를 받는 파라미터가 가장 흔하므로 먼저 본다.
            arguments[i] = parameter.getType().isInstance(exception)
                    ? exception
                    : resolveArgument(parameter, handlerMethod, context);
        }

        Object returned = handlerMethod.getMethod().invoke(handlerMethod.getBean(), arguments);
        return toResponse(returned, handlerMethod.getMethod(), HttpStatus.INTERNAL_SERVER_ERROR);
    }

    /**
     * 404와 405를 가른다.
     * <p>
     * 매핑 조회를 한 단계로만 하면 모든 실패가 404가 된다. "경로가 없다"와
     * "그 경로는 이 메서드를 받지 않는다"는 클라이언트에게 전혀 다른 정보다.
     */
    private HttpResponse handleNoMatch(HttpRequest request) {
        Set<HttpMethod> allowed = handlerMapping.findAllowedMethods(request.getPath());
        if (allowed.isEmpty()) {
            return HttpResponse.of(HttpStatus.NOT_FOUND,
                    "처리할 핸들러가 없습니다: " + request.getPath());
        }

        // 405 응답에는 Allow 헤더로 무엇이 가능한지 알려주는 것이 HTTP 규약이다.
        String allowHeader = allowed.stream().map(Enum::name).sorted()
                .collect(Collectors.joining(", "));
        return HttpResponse.of(HttpStatus.METHOD_NOT_ALLOWED,
                        request.getMethod() + "는 허용되지 않습니다. 가능: " + allowHeader)
                .withHeader("Allow", allowHeader);
    }

    private HttpResponse invokeAndConvert(HandlerMatch match, HttpRequest request)
            throws InvocationTargetException, IllegalAccessException {
        HandlerMethod handlerMethod = match.getHandlerMethod();
        RequestContext context = new RequestContext(request, match.getPathVariables());
        Object[] arguments = resolveArguments(handlerMethod, context);

        Object returned = handlerMethod.getMethod().invoke(handlerMethod.getBean(), arguments);
        return toResponse(returned, handlerMethod.getMethod(), HttpStatus.OK);
    }

    /**
     * 핸들러 파라미터를 채운다.
     * <p>
     * 파라미터마다 <b>첫 번째로 지원하는 리졸버</b>에 위임한다. 디스패처는 어떤 바인딩 방식이
     * 있는지 알 필요가 없다 — 이것이 Phase 2에서 생성자 파라미터에 빈을 채운 것과
     * 완전히 같은 구조다. 채우는 재료가 빈에서 요청 데이터로 바뀌었을 뿐.
     */
    private Object[] resolveArguments(HandlerMethod handlerMethod, RequestContext context) {
        Parameter[] parameters = handlerMethod.getMethod().getParameters();
        Object[] arguments = new Object[parameters.length];

        for (int i = 0; i < parameters.length; i++) {
            arguments[i] = resolveArgument(parameters[i], handlerMethod, context);
        }
        return arguments;
    }

    private Object resolveArgument(Parameter parameter, HandlerMethod handlerMethod,
                                   RequestContext context) {
        return argumentResolvers.stream()
                .filter(resolver -> resolver.supports(parameter))
                .findFirst()
                .orElseThrow(() -> new UnsupportedParameterException(parameter, handlerMethod))
                .resolve(parameter, context);
    }

    /**
     * 핸들러 반환값을 응답으로 바꾼다.
     * <p>
     * 흔한 경우({@code String} 반환)는 {@code defaultStatus}로 감싸고,
     * {@code @ResponseStatus}가 있으면 그것을, {@link HttpResponse}를 반환하면 그것을 쓴다.
     *
     * @param defaultStatus 정상 핸들러는 200, 예외 핸들러는 500.
     *                      <b>실제 Spring은 예외 핸들러도 기본 200</b>이지만, 그러면
     *                      상태 지정을 깜빡했을 때 실패가 성공으로 보고된다. 여기서는
     *                      "예외가 났는데 상태를 안 알려줬다"는 사실을 500으로 드러낸다.
     */
    private HttpResponse toResponse(Object returned, Method method, HttpStatus defaultStatus) {
        if (returned instanceof HttpResponse response) {
            return response;
        }

        ResponseStatus responseStatus = method.getAnnotation(ResponseStatus.class);
        HttpStatus status = responseStatus != null ? responseStatus.value() : defaultStatus;

        if (returned == null) {
            return HttpResponse.of(status, "");
        }
        // 문자열은 그대로 본문이 된다. 그 외의 객체는 JSON으로 직렬화한다.
        // Spring은 @ResponseBody 유무와 Accept 헤더로 판단하지만, 뷰가 없는 우리에게는
        // "문자열이냐 아니냐"만으로 충분하다 — 규칙이 하나면 어노테이션도 필요 없다.
        if (returned instanceof String text) {
            return HttpResponse.of(status, text);
        }
        return HttpResponse.json(status, returned);
    }

    /**
     * 어떤 핸들러도 잡지 못한 예외의 마지막 방어선.
     * <p>
     * 여기서 잡지 않으면 커넥션이 그냥 끊긴다. 사용자에게 무엇이 보이는지까지가 프레임워크의 책임.
     */
    private HttpResponse serverError(Throwable cause) {
        // 학습용이라 콘솔에 남긴다. 실제 프레임워크라면 로깅 추상화를 거친다.
        System.err.println("[mini-spring] 핸들러 처리 중 예외: " + cause);
        cause.printStackTrace();

        return HttpResponse.of(HttpStatus.INTERNAL_SERVER_ERROR,
                cause.getClass().getSimpleName() + ": " + cause.getMessage());
    }
}
