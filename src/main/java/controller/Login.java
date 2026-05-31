package controller;


import dao.UserDAO;
import model.AbsDao;
import model.User;
import model.UserID;
import service.UserService;

import java.io.IOException;
import java.time.LocalDateTime;
import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;

@WebServlet("/LoginServlet")
public class Login extends HttpServlet {
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        doPost(request, response);
    }




    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        response.setContentType("text/html;charset=UTF-8");
        request.setCharacterEncoding("UTF-8");

        String action = request.getParameter("action");
        if (action == null) action = "";

        if ("loginFacebook".equals(action)) {
            loginFacebook(request, response);
            return;
        }

        String username = request.getParameter("username");
        String password = request.getParameter("password");

        // Giữ nguyên theo cách bạn đang làm hiện tại (hash rồi so trong DB)
        String hashedPassword = PasswordUtils.hashPassword(password);

        boolean loginSuccess = new UserDAO().loginUser(username, hashedPassword);

        if (!loginSuccess) {
            handleLoginFailure(response, request, "Tài khoản chưa được kích hoạt ");
            return;
        }

        // Lấy user sau khi login OK
        User user = UserDAO.getUserInfo(username);
        if (user == null) {
            response.sendRedirect("login.jsp");
            return;
        }

        // Redirect theo role
        if (user.getRoleId() == 2) {
            // USER
            handleUserLoginSuccess(request, response, user, "index.jsp");
        } else if (user.getRoleId() == 1) {
            // ADMIN
            handleUserLoginSuccess(request, response, user, request.getContextPath() + "/pageAdminController");
        } else {
            // Không có quyền / role lạ
            response.sendRedirect("login.jsp");
        }
    }

    private void handleUserLoginSuccess(HttpServletRequest request,
                                        HttpServletResponse response,
                                        User user,
                                        String redirectPage) throws IOException {

        // 1) Chống session fixation: hủy session cũ
        HttpSession old = request.getSession(false);
        if (old != null) old.invalidate();

        // 2) Tạo session mới
        HttpSession session = request.getSession(true);
        session.setMaxInactiveInterval(15 * 60); // 15 phút

        // 3) Lưu session (giữ "user" để code cũ của bạn không bị vỡ)
        session.setAttribute("user", user);
        session.setAttribute("roleId", user.getRoleId());
        session.setAttribute("userId", user.getId());

        // 4) Tránh gọi UserDAO.getUserName() vì hàm đó của bạn đang return null
        session.setAttribute("name", user.getFullName());

        // 5) BỎ dùng static/global (rất nguy hiểm khi nhiều user)
        // UserID.setUserID(user.getId());

        response.sendRedirect(redirectPage);
    }


    private void handleLoginFailure(HttpServletResponse response, HttpServletRequest request, String errorMessage) throws IOException {
        HttpSession session = request.getSession();
        session.setAttribute("message2", errorMessage);
        response.sendRedirect("login.jsp");
    }

    private void loginFacebook(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        String fullname = req.getParameter("name");
        String id = req.getParameter("id");
        String email = req.getParameter("email");
        User user = UserService.getInstance().checkProviderUserId(id);
        if (user == null) {
            user = new User();
            user.setRoleId(2);
            user.setUserName(id);
            user.setPassword(PasswordUtils.hashPassword(id));
            user.setFullName(fullname);
            user.setCreatedAt(LocalDateTime.now());
            user.setEmail(email);
            user.setProvider("facebook");
            user.setProviderUserId(id);
            UserService.getInstance().insertUser(user);
        }
        HttpSession session = req.getSession();
        UserID.setUserID(user.getId());
        session.setAttribute("user", user);
        String name = UserDAO.getUserName(user.getUserName());
        session.setAttribute("name", name);
        resp.sendRedirect("/ProjectLTW_war/trangchu");
    }

}
