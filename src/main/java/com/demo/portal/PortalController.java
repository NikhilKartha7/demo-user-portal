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
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.util.HtmlUtils;

@RestController
public class PortalController {

    private static final String SESSION_USER = "user";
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

    @GetMapping("/register")
    public ModelAndView registerPage() {
        return new ModelAndView("forward:/register.html");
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
            session.setAttribute(SESSION_USER, u.username());
            return page(HttpStatus.OK, "Signed in as " + HtmlUtils.htmlEscape(u.username()) + ".");
        }).orElseGet(() -> page(HttpStatus.UNAUTHORIZED, "Wrong username or password."));
    }

    @PostMapping("/logout")
    public ResponseEntity<String> logout(HttpSession session) {
        session.invalidate();
        return ResponseEntity.status(HttpStatus.FOUND).header("Location", "/").body("");
    }

    /** Small message page: the no-JavaScript fallback. The sign-in and register pages read its .msg text. */
    private static ResponseEntity<String> page(HttpStatus status, String message) {
        String html = """
                <!DOCTYPE html><html lang="en"><head><meta charset="utf-8">
                <meta name="viewport" content="width=device-width, initial-scale=1">
                <title>User Portal</title><link rel="stylesheet" href="/style.css"></head>
                <body><div class="message"><div class="box">
                <div class="brand"><span class="mark" aria-hidden="true">UP</span>User Portal</div>
                <p class="msg">%s</p><a class="button" href="/">Back to sign in</a>
                </div></div></body></html>""".formatted(message);
        return ResponseEntity.status(status).contentType(MediaType.TEXT_HTML).body(html);
    }
}
