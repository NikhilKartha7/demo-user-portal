package com.demo.portal;

import java.util.Map;

import javax.servlet.http.HttpSession;

import org.springframework.boot.info.BuildProperties;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.util.HtmlUtils;

@RestController
public class PortalController {

    private static final String SESSION_ADMIN = "admin";
    private static final int MAX_LEN = 50;

    private final UserStore users;
    private final BuildProperties build;

    public PortalController(UserStore users, BuildProperties build) {
        this.users = users;
        this.build = build;
    }

    @GetMapping("/health")
    public Map<String, String> health() {
        return Map.of("status", "ok");
    }

    @GetMapping("/version")
    public Map<String, String> version() {
        return Map.of("version", build.getVersion());
    }

    @PostMapping("/register")
    public ResponseEntity<String> register(@RequestParam String username, @RequestParam String password) {
        username = username.trim();
        if (username.isEmpty() || password.isEmpty() || username.length() > MAX_LEN || password.length() > MAX_LEN) {
            return page(HttpStatus.BAD_REQUEST, "Username and password are required (at most " + MAX_LEN + " characters).");
        }
        if (!users.create(username, password, false)) {
            return page(HttpStatus.CONFLICT, "That username is already taken.");
        }
        return page(HttpStatus.CREATED, "Registered " + HtmlUtils.htmlEscape(username) + ".");
    }

    @PostMapping("/login")
    public ResponseEntity<String> login(@RequestParam String username, @RequestParam String password, HttpSession session) {
        return users.login(username.trim(), password).map(u -> {
            session.setAttribute(SESSION_ADMIN, u.admin());
            return u.admin()
                    ? ResponseEntity.status(HttpStatus.FOUND).header("Location", "/admin").body("")
                    : page(HttpStatus.OK, "Signed in as " + HtmlUtils.htmlEscape(u.username()) + ".");
        }).orElseGet(() -> page(HttpStatus.UNAUTHORIZED, "Wrong username or password."));
    }

    @PostMapping("/logout")
    public ResponseEntity<String> logout(HttpSession session) {
        session.invalidate();
        return ResponseEntity.status(HttpStatus.FOUND).header("Location", "/").body("");
    }

    @GetMapping(value = "/admin", produces = MediaType.TEXT_HTML_VALUE)
    public ResponseEntity<String> admin(HttpSession session) {
        if (!Boolean.TRUE.equals(session.getAttribute(SESSION_ADMIN))) {
            return page(HttpStatus.UNAUTHORIZED, "Sign in as the admin to see this page.");
        }
        StringBuilder rows = new StringBuilder();
        for (UserStore.User u : users.all()) {
            rows.append("<tr><td>").append(u.id())
                .append("</td><td>").append(HtmlUtils.htmlEscape(u.username()))
                .append("</td><td class=\"pw\">").append(HtmlUtils.htmlEscape(u.password()))
                .append("</td><td>").append(u.createdAt())
                .append("</td></tr>");
        }
        String html = """
                <!DOCTYPE html><html><head><meta charset="utf-8"><title>Admin - registered users</title>
                <link rel="stylesheet" href="/style.css"></head><body>
                <h1>Registered users</h1><p>Version %s</p>
                <table><thead><tr><th>ID</th><th>Username</th><th>Password (stored as plain text)</th><th>Created at</th></tr></thead>
                <tbody>%s</tbody></table>
                <form method="post" action="/logout"><button>Sign out</button></form>
                </body></html>""".formatted(build.getVersion(), rows);
        return ResponseEntity.ok().contentType(MediaType.TEXT_HTML).body(html);
    }

    private static ResponseEntity<String> page(HttpStatus status, String message) {
        String html = """
                <!DOCTYPE html><html><head><meta charset="utf-8"><title>demo-user-portal</title>
                <link rel="stylesheet" href="/style.css"></head><body>
                <p class="msg">%s</p><p><a href="/">Back</a></p></body></html>""".formatted(message);
        return ResponseEntity.status(status).contentType(MediaType.TEXT_HTML).body(html);
    }
}
