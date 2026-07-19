package com.minispring.sample.edge;

import com.minispring.annotation.Component;

/**
 * @Component가 붙었지만 추상 클래스 — 인스턴스화할 수 없으므로 스캔에서 제외되어야 한다.
 */
@Component
public abstract class AbstractComponent {
}
