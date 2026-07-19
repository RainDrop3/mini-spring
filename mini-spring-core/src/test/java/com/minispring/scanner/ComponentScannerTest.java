package com.minispring.scanner;

import com.minispring.sample.MemberRepository;
import com.minispring.sample.MemberService;
import com.minispring.sample.MemoryMemberRepository;
import com.minispring.sample.PlainClass;
import com.minispring.sample.edge.AbstractComponent;
import com.minispring.sample.edge.ComponentAnnotation;
import com.minispring.sample.edge.ComponentInterface;
import com.minispring.sample.sub.OrderService;
import com.minispring.scanonly.EagerComponent;
import com.minispring.scanonly.ScanInitFlag;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assumptions.assumeTrue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Day 3 — 컴포넌트 스캔 검증.
 */
class ComponentScannerTest {

    private static final String SAMPLE_PACKAGE = "com.minispring.sample";

    private final ComponentScanner scanner = new ComponentScanner();

    @Test
    @DisplayName("@Component가 붙은 클래스만, 하위 패키지까지 찾아낸다 (Day 3 완료 기준)")
    void 컴포넌트만_정확히_골라낸다() {
        Set<Class<?>> found = scanner.scan(SAMPLE_PACKAGE);

        assertEquals(
                Set.of(MemoryMemberRepository.class, MemberService.class, OrderService.class),
                found);
    }

    @Test
    @DisplayName("한글이 포함된 경로에서도 스캔된다 — URL 퍼센트 인코딩 디코딩 확인")
    void 한글_경로에서도_스캔된다() {
        // 이 프로젝트 경로에는 '카카오테크캠퍼스/계절학기'가 들어 있다.
        // URLDecoder를 빠뜨리면 디렉토리를 못 찾아 결과가 조용히 비어버린다.
        String classpathEntry = MemberService.class.getProtectionDomain()
                .getCodeSource().getLocation().getPath();
        assumeTrue(classpathEntry.contains("%"),
                "경로에 인코딩된 문자가 없으면 이 검증은 의미가 없으므로 건너뛴다");

        assertFalse(scanner.scan(SAMPLE_PACKAGE).isEmpty());
    }

    @Test
    @DisplayName("@Component 미부착 클래스는 제외된다")
    void 미부착_클래스는_제외된다() {
        Set<Class<?>> found = scanner.scan(SAMPLE_PACKAGE);

        assertFalse(found.contains(PlainClass.class));
        assertFalse(found.contains(MemberRepository.class));

        // 다만 "후보 수집" 단계에서는 분명히 읽혔다 — 걸러진 것은 필터링 단계다.
        assertTrue(scanner.findAllClasses(SAMPLE_PACKAGE).contains(PlainClass.class));
    }

    @Test
    @DisplayName("인스턴스화할 수 없는 타입은 @Component가 붙어 있어도 제외된다")
    void 인스턴스화_불가_타입은_제외된다() {
        Set<Class<?>> found = scanner.scan(SAMPLE_PACKAGE);

        assertFalse(found.contains(ComponentInterface.class), "인터페이스");
        assertFalse(found.contains(AbstractComponent.class), "추상 클래스");
        assertFalse(found.contains(ComponentAnnotation.class), "어노테이션 타입");
    }

    @Test
    @DisplayName("하위 패키지만 지정하면 그 아래만 스캔된다")
    void 스캔_범위는_지정한_패키지_이하다() {
        Set<Class<?>> found = scanner.scan("com.minispring.sample.sub");

        assertEquals(Set.of(OrderService.class), found);
    }

    @Test
    @DisplayName("존재하지 않는 패키지를 스캔하면 빈 결과를 준다 (예외가 아니다)")
    void 존재하지_않는_패키지() {
        assertTrue(scanner.scan("com.minispring.없는패키지").isEmpty());
    }

    @Test
    @DisplayName("basePackage가 비어 있으면 예외")
    void 빈_basePackage는_예외() {
        assertThrows(IllegalArgumentException.class, () -> scanner.scan(""));
        assertThrows(IllegalArgumentException.class, () -> scanner.scan(null));
    }

    @Test
    @DisplayName("스캔은 클래스를 초기화하지 않는다 — static 블록이 실행되면 안 된다")
    void 스캔은_클래스를_초기화하지_않는다() {
        assertFalse(ScanInitFlag.touched);

        Set<Class<?>> found = scanner.scan("com.minispring.scanonly");
        assertEquals(Set.of(EagerComponent.class), found);

        // 스캔되어 Set에 담겼는데도 static 블록은 아직 실행되지 않았다.
        // (Class.forName(name, false, loader)의 효과 — Day 1에서 확인한 로딩/초기화 분리)
        assertFalse(ScanInitFlag.touched, "스캔 단계에서 static 블록이 실행되면 부작용이 생긴다");
    }
}
