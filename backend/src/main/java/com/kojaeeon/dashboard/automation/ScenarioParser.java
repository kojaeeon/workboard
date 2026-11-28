package com.kojaeeon.dashboard.automation;

import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.kojaeeon.dashboard.shared.Frontmatter;
import java.net.URI;
import java.util.*;
import org.springframework.stereotype.Component;

/** UI 테스트 MD의 단계와 브라우저 설정을 검증합니다. 별도 브라우저 MD에 명시한 필드만 병합하고 화면 입력을 최종 적용합니다. */
@Component
public class ScenarioParser {

  public record Viewport(Integer width, Integer height) {
    public Viewport {
      width = width == null ? 1440 : width;
      height = height == null ? 1000 : height;
      if (
        width < 1 || width > 16384 || height < 1 || height > 16384
      ) throw new IllegalArgumentException("브라우저 크기는 1~16384입니다.");
    }
  }

  public record BrowserConfig(
    String browser,
    String executable_path,
    Viewport viewport,
    String base_url,
    Integer timeout,
    Boolean headless
  ) {
    public BrowserConfig {
      browser = browser == null ? "chromium" : browser;
      viewport = viewport == null ? new Viewport(null, null) : viewport;
      base_url = base_url == null ? "http://127.0.0.1:8080" : base_url;
      timeout = timeout == null ? 10000 : timeout;
      headless = headless == null ? false : headless;
      if (
        !Set.of("chromium", "firefox", "webkit").contains(browser)
      ) throw new IllegalArgumentException("지원하는 브라우저는 chromium, firefox, webkit입니다.");
      validateUrl(base_url);
      checkTimeout(timeout);
      if (executable_path != null) executable_path = executable_path.strip().isEmpty()
        ? null
        : executable_path.strip();
    }
  }

  public record Step(
    String action,
    String label,
    String selector,
    String id,
    String role,
    String name,
    String text,
    Map<String, String> attr,
    String syscode,
    Boolean exact,
    Integer nth,
    JsonNode value,
    String url,
    Integer timeout,
    @com.fasterxml.jackson.annotation.JsonProperty("case") String caseId,
    ReportStep report
  ) {
    public Step {
      label = empty(label);
      selector = empty(selector);
      id = empty(id);
      role = empty(role);
      name = empty(name);
      text = empty(text);
      syscode = empty(syscode);
      url = empty(url);
      caseId = empty(caseId);
      if (!caseId.isEmpty()) identifier(caseId);
      if (report != null && !"screenshot".equals(action)) throw new IllegalArgumentException(
        "report는 screenshot 동작에만 지정하세요."
      );
      attr = attr == null ? Map.of() : Map.copyOf(attr);
      exact = exact == null ? true : exact;
      if (
        action == null ||
        !Set.of(
          "goto",
          "menu",
          "click",
          "dblclick",
          "text",
          "fill",
          "jsfill",
          "select",
          "check",
          "uncheck",
          "press",
          "wait",
          "assert_text",
          "assert_visible",
          "screenshot",
          "popup",
          "frame",
          "main_frame"
        ).contains(action)
      ) throw new IllegalArgumentException("지원하지 않는 action: " + action);
      if (value != null && !value.isValueNode()) throw new IllegalArgumentException(
        "value는 문자열·숫자·불리언이어야 합니다."
      );
      boolean hasValue = value != null && !value.isNull();
      if (action.equals("goto") && url.isEmpty() && !hasValue) throw new IllegalArgumentException(
        "goto: url 또는 value가 필요합니다."
      );
      if (
        action.equals("frame") && selector.isEmpty() && !hasValue
      ) throw new IllegalArgumentException("frame: iframe selector 또는 value가 필요합니다.");
      if (
        !Set.of("goto", "frame", "screenshot", "main_frame").contains(action) &&
        selector.isEmpty() &&
        id.isEmpty() &&
        role.isEmpty() &&
        label.isEmpty() &&
        text.isEmpty() &&
        attr.isEmpty() &&
        syscode.isEmpty()
      ) throw new IllegalArgumentException(action + ": 대상을 지정하세요.");
      if (
        Set.of("text", "fill", "jsfill", "select", "press", "assert_text").contains(action) &&
        !hasValue
      ) throw new IllegalArgumentException(action + ": value가 필요합니다.");
      if (nth != null && nth < 0) throw new IllegalArgumentException("nth는 0 이상이어야 합니다.");
      if (timeout != null) checkTimeout(timeout);
      if (
        attr
          .keySet()
          .stream()
          .anyMatch(key -> !key.matches("[A-Za-z_][\\w:.-]*"))
      ) throw new IllegalArgumentException("attr 키는 HTML 속성 이름이어야 합니다.");
    }

    public String target() {
      for (String s : List.of(label, name, selector, id, text, url, syscode))
        if (!s.isEmpty()) return s;
      return "";
    }

    public String stringValue() {
      return value == null || value.isNull()
        ? ""
        : value.isBoolean()
          ? value.asBoolean()
            ? "True"
            : "False"
          : value.asText();
    }
  }

  /** 요소 검색 label과 별개인 보고서용 업무 단계입니다. expected는 문서 설명이며 검증 명령이 아닙니다. */
  public record ReportStep(String id, String title, String expected) {
    public ReportStep {
      identifier(id);
      title = empty(title).strip();
      expected = empty(expected).strip();
      if (title.isBlank() || title.length() > 200 || expected.length() > 2000)
        throw new IllegalArgumentException("보고 단계 제목은 1~200자, 기대 결과는 2000자 이하로 작성하세요.");
    }
  }

  public record CaseDefinition(String title, String precondition) {
    public CaseDefinition {
      title = empty(title).strip();
      precondition = empty(precondition).strip();
      if (title.isBlank() || title.length() > 200 || precondition.length() > 2000)
        throw new IllegalArgumentException("케이스 제목은 1~200자, 사전 조건은 2000자 이하로 작성하세요.");
    }
  }

  private static void identifier(String value) {
    if (value == null || !value.matches("[A-Za-z][A-Za-z0-9_-]{0,63}"))
      throw new IllegalArgumentException("케이스·보고 단계 ID는 영문으로 시작하는 64자 이하 식별자여야 합니다.");
  }

  public record Scenario(
    String title,
    Map<String, Object> work_item,
    BrowserConfig browser,
    List<Step> steps,
    Map<String, CaseDefinition> cases
  ) {}

  private final Frontmatter frontmatter;
  private final ObjectMapper json;

  public ScenarioParser(Frontmatter frontmatter, ObjectMapper json) {
    this.frontmatter = frontmatter;
    this.json = json;
  }

  private static String empty(String value) {
    return Objects.requireNonNullElse(value, "");
  }

  static void checkTimeout(int value) {
    if (value < 100 || value > 120000) throw new IllegalArgumentException(
      "timeout은 100~120000ms입니다."
    );
  }

  public static void validateUrl(String value) {
    try {
      var uri = URI.create(value);
      if (
        !Set.of("http", "https").contains(empty(uri.getScheme())) ||
        uri.getRawAuthority() == null ||
        uri.getRawAuthority().isBlank()
      ) throw new IllegalArgumentException();
    } catch (RuntimeException e) {
      throw new IllegalArgumentException("시작 URL은 http:// 또는 https:// 주소여야 합니다.");
    }
  }

  private <T> T convert(Object value, Class<T> type) {
    try {
      return json.convertValue(value, type);
    } catch (IllegalArgumentException e) {
      Throwable cause = e;
      while (cause.getCause() != null) cause = cause.getCause();
      throw new IllegalArgumentException("프론트매터 검증 실패: " + cause.getMessage());
    }
  }

  public Scenario parse(String markdown) {
    var metadata = frontmatter.read(markdown);
    if (
      !(metadata.get("step") instanceof List<?> raw) || raw.isEmpty() || raw.size() > 500
    ) throw new IllegalArgumentException("step에 1~500개 단계가 필요합니다.");
    if (
      !(metadata.getOrDefault("workItem", Map.of()) instanceof Map<?, ?>)
    ) throw new IllegalArgumentException("workItem은 key: value 형식이어야 합니다.");
    @SuppressWarnings("unchecked")
    var work = (Map<String, Object>) metadata.getOrDefault("workItem", Map.of());
    var browser = convert(metadata.getOrDefault("browser", Map.of()), BrowserConfig.class);
    if (browser == null) throw new IllegalArgumentException(
      "browser는 key: value 형식이어야 합니다."
    );
    String title = String.valueOf(
      metadata.getOrDefault(
        "title",
        work.getOrDefault("serviceNm", work.getOrDefault("menu", "UI 시나리오"))
      )
    );
    var cases = new LinkedHashMap<String, CaseDefinition>();
    if (metadata.containsKey("cases")) {
      if (!(metadata.get("cases") instanceof Map<?, ?> definitions))
        throw new IllegalArgumentException("cases는 케이스 ID: {title, precondition} 형식이어야 합니다.");
      definitions.forEach((key, value) -> {
        String id = String.valueOf(key);
        identifier(id);
        var definition = convert(value, CaseDefinition.class);
        if (definition == null) throw new IllegalArgumentException("케이스 정의를 입력하세요.");
        cases.put(id, definition);
      });
    }
    var scenario = new Scenario(
      title,
      work,
      browser,
      raw
        .stream()
        .map(value -> {
          var step = convert(value, Step.class);
          if (step == null) throw new IllegalArgumentException(
            "step은 key: value 형식이어야 합니다."
          );
          return step;
        })
        .toList(),
      Collections.unmodifiableMap(cases)
    );
    // 실행 전에 구간을 결정해야 보고용 촬영 이전 실패도 올바른 업무 단계에 연결됩니다.
    ScenarioReports.plan(scenario);
    return scenario;
  }

  public ObjectNode browserOverride(String markdown) {
    var metadata = frontmatter.read(markdown);
    if (!metadata.containsKey("browser")) throw new IllegalArgumentException(
      "browser 항목이 필요합니다."
    );
    Object raw = metadata.get("browser") instanceof Map<?, ?> ? metadata.get("browser") : metadata;
    convert(raw, BrowserConfig.class);
    return json.valueToTree(raw);
  }

  public BrowserConfig effective(
    BrowserConfig base,
    String overrideMarkdown,
    String baseUrl,
    Boolean headed
  ) {
    ObjectNode result = json.valueToTree(base);
    if (overrideMarkdown != null && !overrideMarkdown.isBlank()) {
      ObjectNode override = browserOverride(overrideMarkdown);
      if (override.has("viewport") && override.get("viewport").isObject()) {
        ObjectNode viewport = (ObjectNode) result.get("viewport");
        viewport.setAll((ObjectNode) override.get("viewport"));
        override.set("viewport", viewport);
      }
      result.setAll(override);
    }
    if (baseUrl != null) result.put("base_url", baseUrl);
    if (headed != null) result.put("headless", !headed);
    return convert(result, BrowserConfig.class);
  }
}
