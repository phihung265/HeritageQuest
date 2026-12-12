package com.heritagequest.progress.config;

/**
 * Thông tin người dùng mà Gateway đã xác thực JWT và inject qua header.
 *
 * <p>Theo contract v1.0 mục 2: Gateway verify JWT xong tự gắn
 * {@code X-User-Id} và {@code X-User-Role}; service backend chỉ đọc header,
 * <b>không verify lại JWT</b>.
 *
 * <p>Được giữ trong ThreadLocal, {@link GatewayHeadersFilter} nạp ở đầu mỗi
 * request và dọn sạch ở cuối request.
 */
public final class UserContext {

    private static final ThreadLocal<UserContext> HOLDER = new ThreadLocal<>();

    private final String userId;
    private final String role;

    private UserContext(String userId, String role) {
        this.userId = userId;
        this.role = role;
    }

    public static void set(String userId, String role) {
        HOLDER.set(new UserContext(userId, role));
    }

    public static void clear() {
        HOLDER.remove();
    }

    public static UserContext current() {
        return HOLDER.get();
    }

    /** UserId hiện tại, hoặc null nếu request không đi qua Gateway (gọi trực tiếp). */
    public static String currentUserId() {
        UserContext ctx = HOLDER.get();
        return ctx == null ? null : ctx.userId;
    }

    public static String currentRole() {
        UserContext ctx = HOLDER.get();
        return ctx == null ? null : ctx.role;
    }

    public String getUserId() {
        return userId;
    }

    public String getRole() {
        return role;
    }
}
