package com.demo.portal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.forwardedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.hamcrest.Matchers;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class PortalApplicationTests {

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;

    private void register(String user, String pass) throws Exception {
        mvc.perform(post("/register").param("username", user).param("password", pass)).andExpect(status().isCreated());
    }

    private MockHttpSession adminSession() throws Exception {
        MockHttpSession session = new MockHttpSession();
        mvc.perform(post("/login").session(session)
                        .param("username", PortalApplication.ADMIN_USERNAME)
                        .param("password", PortalApplication.ADMIN_PASSWORD))
                .andExpect(status().isFound())
                .andExpect(header().string("Location", "/admin"));
        return session;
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
                .andExpect(status().isOk());
        mvc.perform(post("/login").param("username", "alice_demo").param("password", "wrong"))
                .andExpect(status().isUnauthorized());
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
    void adminPageNeedsAdmin() throws Exception {
        mvc.perform(get("/admin")).andExpect(status().isUnauthorized());
        register("carol_demo", "fake-pass-3");
        MockHttpSession session = new MockHttpSession();
        mvc.perform(post("/login").session(session).param("username", "carol_demo").param("password", "fake-pass-3"));
        mvc.perform(get("/admin").session(session)).andExpect(status().isUnauthorized());
    }

    @Test
    void adminPageListsUsers() throws Exception {
        register("dave_demo", "fake-pass-4");
        mvc.perform(get("/admin").session(adminSession()))
                .andExpect(status().isOk())
                .andExpect(content().string(Matchers.containsString("dave_demo")));
    }

    @Test
    void usernamesAreHtmlEscaped() throws Exception {
        register("<b>eve</b>", "fake-pass-5");
        mvc.perform(get("/admin").session(adminSession()))
                .andExpect(content().string(Matchers.containsString("&lt;b&gt;eve&lt;/b&gt;")))
                .andExpect(content().string(Matchers.not(Matchers.containsString("<b>eve</b>"))));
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

    /**
     * v1.0.0 is deliberately vulnerable: passwords are stored and shown in plain text. v1.1.0 flips this test to
     * assert that no plain-text password is stored or shown.
     */
    @Test
    void v1_0_0_storesAndShowsPlainTextPasswords() throws Exception {
        register("frank_demo", "fake-pass-6");
        String stored = jdbc.queryForObject("SELECT password FROM users WHERE username = ?", String.class, "frank_demo");
        assertThat(stored).isEqualTo("fake-pass-6");
        mvc.perform(get("/admin").session(adminSession()))
                .andExpect(content().string(Matchers.containsString("fake-pass-6")));
    }
}
