package com.demo.portal;

import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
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
    private static final DateTimeFormatter WHEN = DateTimeFormatter.ofPattern("d MMM yyyy, HH:mm", Locale.ENGLISH);
    private static final String[] AVATAR_COLOURS = {"#4338ca", "#0e7490", "#b45309", "#be185d", "#15803d", "#7c3aed", "#c2410c"};

    // The password column is the point of the demo. v1.0.0 stores and shows passwords in plain text (deliberately).
    private static final String PASSWORD_BADGE = "<span class=\"badge danger\">&#9888; Plain text</span>";
    private static final String PASSWORD_CLASS = "pw plain";
    private static final String PASSWORD_STAT =
            "<div class=\"stat alert\"><div class=\"label\">Password storage</div><div class=\"value small\">&#9888; Plain text</div></div>";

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
        List<UserStore.User> all = users.all();
        StringBuilder rows = new StringBuilder();
        for (UserStore.User u : all) {
            String name = HtmlUtils.htmlEscape(u.username());
            rows.append("<tr><td class=\"id\">").append(u.id()).append("</td>")
                .append("<td><div class=\"user\">").append(avatar(u.username())).append(name)
                .append(u.admin() ? " <span class=\"role\">ADMIN</span>" : "").append("</div></td>")
                .append("<td class=\"").append(PASSWORD_CLASS).append("\">").append(HtmlUtils.htmlEscape(u.password())).append("</td>")
                .append("<td class=\"muted\">").append(WHEN.format(u.createdAt().toLocalDateTime())).append("</td></tr>");
        }
        if (all.isEmpty()) {
            rows.append("<tr><td colspan=\"4\" class=\"empty\">No users yet.</td></tr>");
        }
        String newest = all.stream().max(Comparator.comparing(UserStore.User::createdAt))
                .map(u -> HtmlUtils.htmlEscape(u.username())).orElse("&mdash;");

        String body = """
                <div class="page-head">
                  <h2>Registered users</h2><span class="spacer"></span>
                  <form method="post" action="/logout"><button class="secondary">Sign out</button></form>
                </div>
                <div class="stats">
                  <div class="stat"><div class="label">Total users</div><div class="value">%d</div></div>
                  <div class="stat"><div class="label">Newest signup</div><div class="value small">%s</div></div>
                  %s
                </div>
                <div class="card table-card"><div class="table-wrap"><table>
                  <thead><tr><th>ID</th><th>User</th><th>Password %s</th><th>Created</th></tr></thead>
                  <tbody>%s</tbody>
                </table></div></div>
                """.formatted(all.size(), newest, PASSWORD_STAT, PASSWORD_BADGE, rows);
        return ResponseEntity.ok().contentType(MediaType.TEXT_HTML).body(layout("Admin dashboard", body));
    }

    private static String avatar(String username) {
        String initials = HtmlUtils.htmlEscape(username.substring(0, Math.min(2, username.length())).toUpperCase(Locale.ROOT));
        String colour = AVATAR_COLOURS[Math.floorMod(username.hashCode(), AVATAR_COLOURS.length)];
        return "<span class=\"avatar\" style=\"background:" + colour + "\" aria-hidden=\"true\">" + initials + "</span>";
    }

    private String layout(String title, String body) {
        return """
                <!DOCTYPE html><html lang="en"><head><meta charset="utf-8">
                <meta name="viewport" content="width=device-width, initial-scale=1">
                <title>%s &middot; User Portal</title><link rel="stylesheet" href="/style.css"></head><body>
                <header class="topbar"><div class="inner">
                  <div class="logo" aria-hidden="true">UP</div><h1>User Portal</h1><span class="spacer"></span>
                  <span class="badge version">v%s</span>
                </div></header>
                <main>%s</main></body></html>""".formatted(title, build.getVersion(), body);
    }

    private ResponseEntity<String> page(HttpStatus status, String message) {
        String body = """
                <div class="center"><div class="card"><p class="msg">%s</p>
                <a class="button" href="/">Back</a></div></div>""".formatted(message);
        return ResponseEntity.status(status).contentType(MediaType.TEXT_HTML).body(layout("User Portal", body));
    }
}
