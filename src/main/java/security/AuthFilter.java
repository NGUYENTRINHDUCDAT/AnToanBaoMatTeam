package security;

import javax.servlet.*;
import javax.servlet.annotation.WebFilter;
import javax.servlet.http.*;
import java.io.IOException;

@WebFilter("/*")
public class AuthFilter implements Filter {

    @Override
    public void init(FilterConfig filterConfig) throws ServletException {

    }

    @Override
    public void doFilter(ServletRequest req, ServletResponse res, FilterChain chain)
            throws IOException, ServletException {

        HttpServletRequest request = (HttpServletRequest) req;
        HttpServletResponse response = (HttpServletResponse) res;

        String ctx = request.getContextPath();
        String uri = request.getRequestURI();
        String path = uri.substring(ctx.length());

        // ✅ 0) Bỏ qua toàn bộ luồng VNPAY để không bao giờ bị redirect/chặn
        if (path.toLowerCase().contains("vnpay")) {
            chain.doFilter(req, res);
            return;
        }

        // ✅ public + static
        if (isPublic(path)) {
            chain.doFilter(req, res);
            return;
        }

        // ✅ protected routes (chỉ chặn admin)
        if (!isProtected(path)) {
            chain.doFilter(req, res);
            return;
        }

        HttpSession session = request.getSession(false);
        UserSession userSession = new UserSession(session);

        if (!userSession.isLoggedIn()) {
            // Nếu là request AJAX thì trả 401 (đừng redirect làm vỡ JSON)
            if (isAjax(request)) {
                response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                response.setContentType("application/json;charset=UTF-8");
                response.getWriter().write("{\"code\":401,\"message\":\"Vui lòng đăng nhập\"}");
                return;
            }
            response.sendRedirect(ctx + "/login.jsp");
            return;
        }

        // ✅ check admin route
        if (path.startsWith("/pageAdminController") && !userSession.isAdmin()) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN, "Bạn không có quyền admin.");
            return;
        }

        chain.doFilter(req, res);
    }

    @Override
    public void destroy() {

    }

    private boolean isPublic(String path) {
        if (path.equals("/login.jsp") || path.equals("/register.jsp")) return true;
        if (path.equals("/LoginServlet") || path.equals("/logOutController")) return true;

        return path.startsWith("/assets") || path.startsWith("/css") || path.startsWith("/js")
                || path.startsWith("/images")
                || path.endsWith(".css") || path.endsWith(".js")
                || path.endsWith(".png") || path.endsWith(".jpg") || path.endsWith(".jpeg")
                || path.endsWith(".webp") || path.endsWith(".svg");
    }

    private boolean isProtected(String path) {
        return path.startsWith("/pageAdminController");
    }

    private boolean isAjax(HttpServletRequest request) {
        String xrw = request.getHeader("X-Requested-With");
        String accept = request.getHeader("Accept");
        return "XMLHttpRequest".equalsIgnoreCase(xrw) ||
                (accept != null && accept.contains("application/json"));
    }

    // helper nhỏ để khỏi cast User nhiều nơi
    private static class UserSession {
        private final HttpSession session;
        UserSession(HttpSession session) { this.session = session; }

        boolean isLoggedIn() {
            return session != null && session.getAttribute(SecurityConst.SESSION_USER) != null;
        }

        boolean isAdmin() {
            if (!isLoggedIn()) return false;
            Object u = session.getAttribute(SecurityConst.SESSION_USER);
            if (!(u instanceof model.User)) return false;
            return ((model.User) u).getRoleId() == SecurityConst.ROLE_ADMIN;
        }
    }
}
