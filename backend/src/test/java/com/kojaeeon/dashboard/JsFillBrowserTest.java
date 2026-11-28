package com.kojaeeon.dashboard;

import static org.assertj.core.api.Assertions.*;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.kojaeeon.dashboard.automation.PlaywrightActions;
import com.kojaeeon.dashboard.automation.ScenarioParser;
import com.kojaeeon.dashboard.shared.Frontmatter;
import com.microsoft.playwright.*;
import java.nio.file.Path;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.junit.jupiter.api.io.TempDir;

/** 실제 Chromium에서 readonly 입력·이벤트·프레임·실패 전파를 검증합니다. */
@EnabledIfSystemProperty(named = "playwright.chromium.executable", matches = ".+")
class JsFillBrowserTest {

  @TempDir
  Path output;

  @Test
  void fillsReadOnlyFieldsAndFramesAndRejectsUnsupportedOrRevertedInputs() {
    var parser = new ScenarioParser(new Frontmatter(), new ObjectMapper());
    try (
      var playwright = Playwright.create(
        new Playwright.CreateOptions().setEnv(Map.of("PLAYWRIGHT_SKIP_BROWSER_DOWNLOAD", "1"))
      );
      var browser = playwright
        .chromium()
        .launch(
          new BrowserType.LaunchOptions()
            .setHeadless(true)
            .setExecutablePath(Path.of(System.getProperty("playwright.chromium.executable")))
        )
    ) {
      var page = browser.newPage();
      page.setContent(
        """
        <input id="customer" readonly><textarea id="memo" readonly></textarea>
        <div id="wrong">not an input</div><input id="reverted" value="original">
        <iframe id="child" srcdoc="<input id='customer' readonly>"></iframe>
        <script>
          window.seen = [];
          for (const type of ['input', 'change']) {
            document.addEventListener(type, event => seen.push([event.type, event.target.value]));
          }
          document.querySelector('#reverted').addEventListener('change', event => {
            event.target.value = 'original';
          });
        </script>
        """
      );
      var actions = new PlaywrightActions(page, "http://localhost", output, 1500);
      var json = new ObjectMapper();
      String value = "001234 한글 ' " + (char) 92;
      String yamlValue = json.valueToTree(value).toString();
      String multiline = value + "\n두 번째 줄";
      String yamlMultiline = json.valueToTree(multiline).toString();
      var steps = parser
        .parse(
          "---\nstep:\n" +
            " - {action: jsfill, id: customer, value: " +
            yamlValue +
            "}\n" +
            " - {action: jsfill, id: memo, value: " +
            yamlMultiline +
            "}\n" +
            " - {action: jsfill, id: memo, value: ''}\n" +
            " - {action: frame, selector: '#child'}\n" +
            " - {action: jsfill, id: customer, value: '0007'}\n" +
            " - {action: main_frame}\n---"
        )
        .steps();
      for (int i = 0; i < steps.size(); i++) actions.execute(steps.get(i), i + 1);
      assertThat(page.locator("#customer").inputValue()).isEqualTo(value);
      assertThat(page.evaluate("seen[2][1]")).isEqualTo(multiline);
      assertThat(page.locator("#memo").inputValue()).isEmpty();
      assertThat(page.frameLocator("#child").locator("#customer").inputValue()).isEqualTo("0007");
      assertThat((Number) page.evaluate("seen.length")).isEqualTo(6);
      for (String id : new String[] { "wrong", "reverted" }) {
        var step = parser
          .parse("---\nstep: [{action: jsfill, id: " + id + ", value: changed}]\n---")
          .steps()
          .get(0);
        assertThatThrownBy(() -> actions.execute(step, 1)).hasMessageContaining("jsfill:");
      }
    }
  }
}
