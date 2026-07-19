package com.minispring.scanonly;

import com.minispring.annotation.Component;

/**
 * static 블록을 가진 @Component.
 * 스캔만으로 초기화되면 안 된다는 것을 증명하기 위한 클래스.
 */
@Component
public class EagerComponent {
    static {
        ScanInitFlag.touched = true;
    }
}
