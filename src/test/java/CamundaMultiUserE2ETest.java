import com.microsoft.playwright.*;
import org.junit.jupiter.api.*;

import java.net.HttpURLConnection;
import java.net.URL;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class CamundaMultiUserE2ETest {

    static Playwright playwright;
    static Browser browser;

    static final String BASE_URL = "http://localhost:8080/camunda";
    static final String WELCOME_PATH = "/app/welcome/default/";
    static final String LOGIN_HASH = "#/login";

    // ===== 共通セレクタ =====
    private static final String SEL_USER = "input#username, input[name='username'], input[placeholder*='ser']";
    private static final String SEL_PASS = "input#password, input[name='password'], input[type='password']";
    private static final String SEL_LOGIN_BTN = "button#login, button[type='submit'], button:has-text('Log in'), button:has-text('Login')";
    private static final String SEL_BRAND = "a.navbar-brand.app-banner .brand-name";

    @BeforeAll
    static void setup() throws Exception {
        waitUntilHttpUp(BASE_URL, 30_000);
        playwright = Playwright.create();
        browser = playwright.chromium().launch(new BrowserType.LaunchOptions().setHeadless(true));
    }

    @AfterAll
    static void teardown() {
        if (browser != null)
            browser.close();
        if (playwright != null)
            playwright.close();
    }

    private static void waitUntilHttpUp(String baseUrl, long timeoutMs) throws Exception {
        long end = System.currentTimeMillis() + timeoutMs;
        Exception last = null;
        while (System.currentTimeMillis() < end) {
            try {
                HttpURLConnection con = (HttpURLConnection) new URL(baseUrl + "/").openConnection();
                con.setConnectTimeout(2000);
                con.setReadTimeout(2000);
                con.setRequestMethod("GET");
                int code = con.getResponseCode();
                if (code >= 200 && code < 500)
                    return; // 2xx〜4xxならサーバ生存とみなす
            } catch (Exception e) {
                last = e;
                Thread.sleep(500);
            }
        }
        throw new RuntimeException("Server is not up at " + baseUrl, last);
    }

    // ===== 小さなセッションホルダ =====
    static class Session implements AutoCloseable {
        final BrowserContext ctx;
        final Page page;

        Session(BrowserContext ctx, Page page) {
            this.ctx = ctx;
            this.page = page;
        }

        @Override
        public void close() {
            ctx.close();
        }
    }

    // ===== ユーザーでログインして Welcome まで進めた Page を返す =====
    private static Session loginAs(String username, String password) {
        BrowserContext ctx = browser.newContext();
        Page page = ctx.newPage();

        // ログイン画面へ
        page.navigate(BASE_URL + WELCOME_PATH + LOGIN_HASH);

        // 入力と送信
        Locator userInput = page.locator(SEL_USER).first();
        Locator passInput = page.locator(SEL_PASS).first();
        userInput.fill(username);
        passInput.fill(password);

        Locator loginBtn = page.locator(SEL_LOGIN_BTN);
        if (loginBtn.count() > 0) {
            loginBtn.first().click();
        } else {
            passInput.press("Enter");
        }

        // 遷移完了待ち
        page.waitForURL("**/app/welcome/**");

        return new Session(ctx, page);
    }

    // ===== 共通化：Welcome のブランド名アサート =====
    private static void assertWelcomeBrand(Page page) {
        Locator brand = page.locator(SEL_BRAND);
        assertThat(brand).isVisible();
        assertEquals("Camunda Welcome", brand.innerText().trim());
    }

    @Test
    void login_two_users_with_common_helpers() {
        // 1人目（例：alice）
        try (Session s1 = loginAs("alice", "alice")) {

            assertWelcomeBrand(s1.page);

            // 2人目（例：bob）— 別セッションでログイン
            try (Session s2 = loginAs("bob", "bob")) {
                
                assertWelcomeBrand(s2.page);

                // ここで s1.page / s2.page を並行操作することも可能
                // 例: 片方で操作 → もう片方で確認、など
            }
        }
    }
}
