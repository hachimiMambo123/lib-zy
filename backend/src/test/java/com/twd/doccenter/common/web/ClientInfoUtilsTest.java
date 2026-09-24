package com.twd.doccenter.common.web;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 客户端信息来源的单测：审计记录里的 IP 与 User-Agent 取错，排查问题时会误导人，
 * 因此把取值优先级与截断规则固定下来。
 */
class ClientInfoUtilsTest {

    @Test
    @DisplayName("优先取 X-Forwarded-For 的第一段（Nginx 转发后的真实客户端 IP）")
    void clientIpPrefersFirstForwardedForEntry() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr("10.0.0.1");
        request.addHeader("X-Forwarded-For", "203.0.113.9, 10.0.0.5");
        request.addHeader("X-Real-IP", "198.51.100.7");

        assertThat(ClientInfoUtils.clientIp(request)).isEqualTo("203.0.113.9");
    }

    @Test
    @DisplayName("没有转发头时退回 X-Real-IP，再退回 remoteAddr")
    void clientIpFallsBackToRealIpThenRemoteAddr() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr("10.0.0.1");
        request.addHeader("X-Real-IP", "198.51.100.7");
        assertThat(ClientInfoUtils.clientIp(request)).isEqualTo("198.51.100.7");

        MockHttpServletRequest plainRequest = new MockHttpServletRequest();
        plainRequest.setRemoteAddr("10.0.0.2");
        assertThat(ClientInfoUtils.clientIp(plainRequest)).isEqualTo("10.0.0.2");
    }

    @Test
    @DisplayName("转发头是 unknown 时忽略它")
    void clientIpIgnoresUnknownForwardedHeader() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr("10.0.0.3");
        request.addHeader("X-Forwarded-For", "unknown");

        assertThat(ClientInfoUtils.clientIp(request)).isEqualTo("10.0.0.3");
    }

    @Test
    @DisplayName("IP 与 User-Agent 按列宽截断，超长不报错")
    void valuesAreTruncatedToColumnWidth() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("X-Forwarded-For", "1".repeat(100));
        request.addHeader("User-Agent", "U".repeat(1500));

        assertThat(ClientInfoUtils.clientIp(request)).hasSize(64);
        assertThat(ClientInfoUtils.userAgent(request)).hasSize(1000);
    }

    @Test
    @DisplayName("没有 User-Agent 时记 unknown，不写 null")
    void missingUserAgentFallsBackToUnknown() {
        assertThat(ClientInfoUtils.userAgent(new MockHttpServletRequest())).isEqualTo("unknown");
    }

    @Test
    @DisplayName("客户端解析：报出「浏览器 / 操作系统」，判断顺序避开 Edge 与 Chrome、iOS 与 macOS 的包含关系")
    void clientTextParsesBrowserAndOs() {
        // Edge 的 UA 里含 Chrome，Chrome 里含 Safari，必须先判更具体的那个
        assertThat(ClientInfoUtils.clientText("Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 "
                + "(KHTML, like Gecko) Chrome/140.0.0.0 Safari/537.36 Edg/140.0.0.0"))
                .isEqualTo("Edge / Windows");
        assertThat(ClientInfoUtils.clientText("Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 "
                + "(KHTML, like Gecko) Chrome/140.0.0.0 Safari/537.36"))
                .isEqualTo("Chrome / Windows");
        assertThat(ClientInfoUtils.clientText("Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) "
                + "AppleWebKit/605.1.15 (KHTML, like Gecko) Version/17.0 Safari/605.1.15"))
                .isEqualTo("Safari / macOS");
        // iPhone 的 UA 里含"like Mac OS X"，也是先判 iOS
        assertThat(ClientInfoUtils.clientText("Mozilla/5.0 (iPhone; CPU iPhone OS 17_0 like Mac OS X) "
                + "AppleWebKit/605.1.15 (KHTML, like Gecko) Version/17.0 Mobile/15E148 Safari/604.1"))
                .isEqualTo("Safari / iOS");
        // 安卓 UA 里含 Linux
        assertThat(ClientInfoUtils.clientText("Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 "
                + "(KHTML, like Gecko) Chrome/140.0.0.0 Mobile Safari/537.36"))
                .isEqualTo("Chrome / Android");
        assertThat(ClientInfoUtils.clientText("Mozilla/5.0 (X11; Linux x86_64; rv:130.0) "
                + "Gecko/20100101 Firefox/130.0"))
                .isEqualTo("Firefox / Linux");
    }

    @Test
    @DisplayName("客户端解析：解析不出来的不猜，返回 null 由页面显示 -")
    void clientTextReturnsNullWhenUnknown() {
        assertThat(ClientInfoUtils.clientText(null)).isNull();
        assertThat(ClientInfoUtils.clientText("unknown")).isNull();
        assertThat(ClientInfoUtils.clientText("")).isNull();
        assertThat(ClientInfoUtils.clientText("curl/8.4.0")).isNull();
    }
}
