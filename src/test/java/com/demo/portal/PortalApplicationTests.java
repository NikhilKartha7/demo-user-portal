package com.demo.portal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.forwardedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.hamcrest.Matchers;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class PortalApplicationTests {

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;

    private void register(String user, String pass) throws Exception {
        mvc.perform(post("/register").param("username", user).param("password", pass)).andExpect(status().isCreated());
    }

    @Test
    void healthIsOk() throws Exception {
        mvc.perform(get("/health")).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("ok"));
    }

    @Test
    void versionMatchesPom() throws Exception {
        String expected = System.getProperty("projectVersion");
        assertThat(expected).as("surefire passes the pom version").isNotBlank();
        mvc.perform(get("/version")).andExpect(status().isOk()).andExpect(jsonPath("$.version").value(expected));
    }

    @Test
    void registerHasItsOwnPage() throws Exception {
        mvc.perform(get("/register")).andExpect(status().isOk()).andExpect(forwardedUrl("/register.html"));
    }

    @Test
    void registerThenLogin() throws Exception {
        register("alice_demo", "fake-pass-1");
        mvc.perform(post("/login").param("username", "alice_demo").param("password", "fake-pass-1"))
                .andExpect(status().isOk())
                .andExpect(content().string(Matchers.containsString("Signed in as alice_demo")));
        mvc.perform(post("/login").param("username", "alice_demo").param("password", "wrong"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void seededDemoAccountCanSignIn() throws Exception {
        mvc.perform(post("/login")
                        .param("username", PortalApplication.ADMIN_USERNAME)
                        .param("password", PortalApplication.ADMIN_PASSWORD))
                .andExpect(status().isOk());
    }

    @Test
    void duplicateUsernameIsRefused() throws Exception {
        register("bob_demo", "fake-pass-2");
        mvc.perform(post("/register").param("username", "bob_demo").param("password", "other"))
                .andExpect(status().isConflict());
    }

    @Test
    void blankInputIsRefused() throws Exception {
        mvc.perform(post("/register").param("username", " ").param("password", "x")).andExpect(status().isBadRequest());
    }

    @Test
    void usernamesAreHtmlEscaped() throws Exception {
        register("<b>eve</b>", "fake-pass-5");
        mvc.perform(post("/login").param("username", "<b>eve</b>").param("password", "fake-pass-5"))
                .andExpect(content().string(Matchers.containsString("&lt;b&gt;eve&lt;/b&gt;")))
                .andExpect(content().string(Matchers.not(Matchers.containsString("<b>eve</b>"))));
    }

    @Test
    void adminPageIsGone() throws Exception {
        mvc.perform(get("/admin")).andExpect(status().isNotFound());
    }

    /** v1.0.0 is deliberately vulnerable: the password fields show what is typed. v1.1.0 flips this to masked. */
    @Test
    void v1_0_0_passwordFieldsAreNotMasked() throws Exception {
        for (String page : new String[] {"/index.html", "/register.html"}) {
            mvc.perform(get(page))
                    .andExpect(status().isOk())
                    .andExpect(content().string(Matchers.containsString("name=\"password\" type=\"text\"")))
                    .andExpect(content().string(Matchers.not(Matchers.containsString("type=\"password\""))));
        }
    }

    /** v1.0.0 also stores passwords as typed (not shown anywhere in the UI). */
    @Test
    void v1_0_0_storesPlainTextPasswords() throws Exception {
        register("frank_demo", "fake-pass-6");
        String stored = jdbc.queryForObject("SELECT password FROM users WHERE username = ?", String.class, "frank_demo");
        assertThat(stored).isEqualTo("fake-pass-6");
    }
}
