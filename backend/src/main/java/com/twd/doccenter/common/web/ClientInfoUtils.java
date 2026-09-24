package com.twd.doccenter.common.web;

import jakarta.servlet.http.HttpServletRequest;

/**
 * 客户端信息来源：登录日志与操作日志都要记「访问来源与客户端信息」。
 *
 * <p>取 IP 的顺序是 {@code X-Forwarded-For} 第一段 → {@code X-Real-IP} → {@code remoteAddr}。
 * 生产部署在 Nginx 之后，Nginx 会覆写这两个头；开发期直连后端时用 remoteAddr。
 * 注意这两个请求头由客户端可伪造，仅用于审计留痕，不作为安全判定依据。
 */
public final class ClientInfoUtils {

    /** {@code sys_login_log.ip} 列宽 */
    private static final int IP_MAX_LENGTH = 64;

    /** {@code sys_login_log.user_agent} 列宽 */
    private static final int USER_AGENT_MAX_LENGTH = 1000;

    private static final String UNKNOWN = "unknown";

    private ClientInfoUtils() {
    }

    /** 客户端 IP，取值超长时按列宽截断，避免插入报错 */
    public static String clientIp(HttpServletRequest request) {
        String ip = firstForwardedFor(request);
        if (isBlank(ip)) {
            ip = request.getHeader("X-Real-IP");
        }
        if (isBlank(ip)) {
            ip = request.getRemoteAddr();
        }
        return truncate(ip.trim(), IP_MAX_LENGTH);
    }

    /** 客户端 User-Agent */
    public static String userAgent(HttpServletRequest request) {
        String userAgent = request.getHeader("User-Agent");
        return truncate(isBlank(userAgent) ? UNKNOWN : userAgent.trim(), USER_AGENT_MAX_LENGTH);
    }

    /** 按列宽截断字符串，null 原样返回 */
    public static String truncate(String value, int maxLength) {
        if (value == null || value.length() <= maxLength) {
            return value;
        }
        return value.substring(0, maxLength);
    }

    /**
     * 从 User-Agent 里解析出便于阅读的「浏览器 / 操作系统」，如 {@code Chrome / Windows}。
     *
     * <p>登录日志页有一列「客户端」显示的就是它（线上显示"Edge / Windows"这类文案）。
     * 原始 User-Agent 长度常常上百字符、直接铺在列表里没法看，因此列表给解析结果、
     * 悬停时再展示原文。解析不出来的写 {@code -}，不猜。
     *
     * <p>判断顺序有讲究：Edge 的 UA 里含 {@code Chrome}、Chrome 含 {@code Safari}，
     * 安卓含 {@code Linux}、iOS 含 {@code like Mac OS X}，因此先判"更具体"的那一个。
     */
    public static String clientText(String userAgent) {
        if (isBlank(userAgent)) {
            return null;
        }
        String browser = browserOf(userAgent);
        String os = osOf(userAgent);
        if (browser == null && os == null) {
            return null;
        }
        return (browser == null ? "其它" : browser) + " / " + (os == null ? "未知系统" : os);
    }

    private static String browserOf(String userAgent) {
        if (userAgent.contains("Edg") || userAgent.contains("Edge")) {
            return "Edge";
        }
        if (userAgent.contains("OPR/") || userAgent.contains("Opera")) {
            return "Opera";
        }
        if (userAgent.contains("Firefox/")) {
            return "Firefox";
        }
        if (userAgent.contains("MSIE ") || userAgent.contains("Trident/")) {
            return "IE";
        }
        if (userAgent.contains("Chrome/")) {
            return "Chrome";
        }
        if (userAgent.contains("Safari/")) {
            return "Safari";
        }
        return null;
    }

    private static String osOf(String userAgent) {
        if (userAgent.contains("Windows")) {
            return "Windows";
        }
        if (userAgent.contains("Android")) {
            return "Android";
        }
        if (userAgent.contains("iPhone") || userAgent.contains("iPad") || userAgent.contains("iOS")) {
            return "iOS";
        }
        if (userAgent.contains("Mac OS X") || userAgent.contains("Macintosh")) {
            return "macOS";
        }
        if (userAgent.contains("Linux")) {
            return "Linux";
        }
        return null;
    }

    private static String firstForwardedFor(HttpServletRequest request) {
        String forwardedFor = request.getHeader("X-Forwarded-For");
        if (isBlank(forwardedFor)) {
            return null;
        }
        int commaIndex = forwardedFor.indexOf(',');
        return commaIndex > 0 ? forwardedFor.substring(0, commaIndex) : forwardedFor;
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank() || UNKNOWN.equalsIgnoreCase(value.trim());
    }
}
