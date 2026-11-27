package com.kojaeeon.dashboard;

import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.fasterxml.jackson.databind.*;
import com.kojaeeon.dashboard.automation.*;
import com.kojaeeon.dashboard.documentgen.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.zip.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.*;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class DocumentGenerationTest {

  static final Path root;

  static {
    try {
      root = Files.createTempDirectory("document-generation-");
    } catch (IOException e) {
      throw new ExceptionInInitializerError(e);
    }
  }

  @DynamicPropertySource
  static void properties(DynamicPropertyRegistry r) {
    r.add("dashboard.db-path", () -> root.resolve("dashboard.db").toString());
    r.add("DASHBOARD_DOCUMENT_PATH", () -> root.resolve("documents").toString());
    r.add("DASHBOARD_UI_TEST_PATH", () -> root.resolve("ui-tests").toString());
  }

  @Autowired
  MockMvc mvc;

  @Autowired
  ObjectMapper json;

  @Autowired
  ScenarioParser parser;

  @Autowired
  UiTestDocumentSource source;

  @Autowired
  DocumentTemplates templates;

  @Autowired
  DocumentGenerationService service;

  @Autowired
  OdsRenderer renderer;

  DocumentGenerationService.Request request(String mode, boolean evidence) {
    return new DocumentGenerationService.Request(
      "builtin",
      mode,
      "",
      "테스트 결과",
      "대시보드",
      "작성자",
      "검토 의견",
      evidence
    );
  }

  String sample() throws IOException {
    return Files.readString(Path.of("src/main/resources/examples/ui-test-report.md"));
  }

  Map<String, byte[]> unzip(byte[] data) throws IOException {
    var out = new LinkedHashMap<String, byte[]>();
    try (var zip = new ZipInputStream(new ByteArrayInputStream(data))) {
      for (ZipEntry e; (e = zip.getNextEntry()) != null; ) out.put(e.getName(), zip.readAllBytes());
    }
    return out;
  }

  byte[] zip(Map<String, byte[]> files) throws IOException {
    var out = new ByteArrayOutputStream();
    try (var zip = new ZipOutputStream(out)) {
      for (var e : files.entrySet()) {
        zip.putNextEntry(new ZipEntry(e.getKey()));
        zip.write(e.getValue());
        zip.closeEntry();
      }
    }
    return out.toByteArray();
  }

  String odsXml(byte[] bytes) throws IOException {
    return new String(unzip(bytes).get("content.xml"), StandardCharsets.UTF_8);
  }

  @Test
  void scenarioPlansReportBoundariesBeforeExecution() throws Exception {
    var scenario = parser.parse(sample());
    var plan = ScenarioReports.plan(scenario);
    assertThat(plan)
      .extracting(ScenarioReports.Segment::id)
      .containsExactly("LOGIN-01", "LOGIN-02", "LOGOUT-01");
    assertThat(plan).extracting(ScenarioReports.Segment::from).containsExactly(1, 4, 9);
    assertThat(plan).extracting(ScenarioReports.Segment::to).containsExactly(3, 8, 11);
    var report = new TestReport(scenario);
    assertThat(report.steps.get(6).report_step_id).isEqualTo("LOGIN-02");
    assertThat(report.steps.get(7).report_step_id).isEqualTo("LOGIN-02");
    assertThat(report.steps.get(8).case_id).isEqualTo("TC-002");
  }

  @Test
  void malformedCaseAndReportDefinitionsAreRejected() throws Exception {
    String md = sample();
    for (String invalid : List.of(
      md.replace("id: LOGIN-02", "id: LOGIN-01"),
      md.replace("case: TC-002", "case: UNKNOWN"),
      md.replace("    case: TC-001\n", ""),
      md
        .replace(
          "  - action: fill\n    label: 사용자명",
          "  - action: fill\n    case: TC-002\n    label: 사용자명"
        )
        .replace("    name: 로그인\n", "    name: 로그인\n    case: TC-001\n"),
      md.replace("  - action: screenshot\n    report:", "  - action: goto\n    url: /\n    report:")
    )) {
      assertThatThrownBy(() -> parser.parse(invalid)).isInstanceOf(IllegalArgumentException.class);
    }
  }

  @Test
  void unlabeledScenariosRemainCompatible() {
    var scenario = parser.parse("---\nstep:\n - {action: screenshot}\n---");
    assertThat(ScenarioReports.plan(scenario)).hasSize(1);
    assertThat(new TestReport(scenario).steps.getFirst().report_step_title).isEqualTo("실행 결과");
  }

  @Test
  void sampleGroupsFailedAndSkippedStepsAndEvidence() throws Exception {
    var model = source.model(request("sample", true), "2026-11-28");
    assertThat(model.cases())
      .extracting(DocumentModel.CaseRow::status)
      .containsExactly("실패", "건너뜀");
    assertThat(model.steps())
      .extracting(DocumentModel.StepRow::status)
      .containsExactly("성공", "실패", "건너뜀");
    assertThat(model.steps().get(1).evidenceIds()).containsExactly("EV-002");
    assertThat(model.evidence().get(1).file()).isEqualTo("failure.png");
    assertThat(model.actions()).hasSize(11);
    assertThat(json.writeValueAsString(model)).doesNotContain("example-password");
  }

  @Test
  void generatedOdsContainsSnapshotNamesTypedNumbersAndImages() throws Exception {
    var generated = service.generate(request("sample", true));
    byte[] bytes = service.download(generated.generation().id());
    var files = unzip(bytes);
    String xml = new String(files.get("content.xml"), StandardCharsets.UTF_8);
    assertThat(files.keySet()).contains(
      "mimetype",
      "content.xml",
      "styles.xml",
      "META-INF/manifest.xml",
      "Pictures/generated-EV-001.png",
      "Pictures/generated-EV-002.png"
    );
    assertThat(new String(files.get("mimetype"), StandardCharsets.UTF_8)).isEqualTo(
      "application/vnd.oasis.opendocument.spreadsheet"
    );
    assertThat(xml)
      .contains(
        "테스트 결과",
        "작성자",
        "LOGIN-02",
        "LOGOUT-01",
        "failure.png",
        "office:value-type=\"float\"",
        "예시 데이터",
        "STEP_ROW"
      )
      .doesNotContain("test-password", "example-password", "DEMO-20261127-001");
    assertThat(service.get(generated.generation().id()).document()).isEqualTo(generated.document());
    assertThat(service.history())
      .extracting(DocumentGenerationService.Generated::id)
      .contains(generated.generation().id());
    assertThat(service.image(generated.generation().id(), "EV-002")).startsWith(
      (byte) 137,
      (byte) 80,
      (byte) 78,
      (byte) 71
    );
    assertThatThrownBy(() -> service.image(generated.generation().id(), "EV-099")).isInstanceOf(
      IllegalArgumentException.class
    );
  }

  @Test
  void staticAndNoEvidenceDocumentsDoNotContainSampleImagesOrRows() throws Exception {
    var sample = service.generate(request("sample", false));
    assertThat(sample.document().evidence()).isEmpty();
    assertThat(unzip(service.download(sample.generation().id())).keySet()).noneMatch(n ->
      n.startsWith("Pictures/")
    );
    var fixed = service.generate(request("static", true));
    assertThat(fixed.document().cases()).isEmpty();
    String xml = odsXml(service.download(fixed.generation().id()));
    assertThat(xml)
      .contains("정적 문서", "포함할 증적이 없습니다")
      .doesNotContain("LOGIN-01", "TC-001", "DEMO-20261127");
  }

  @Test
  void customizedTemplatePreservesStaticTextAndGetsImmutableVersion() throws Exception {
    var files = unzip(templates.read("builtin"));
    String xml = new String(files.get("content.xml"), StandardCharsets.UTF_8)
      .replace("테스트 목적", "사용자가 바꾼 고정 문구")
      .replace("보고서", "내표지");
    files.put("content.xml", xml.getBytes(StandardCharsets.UTF_8));
    var custom = templates.upload("내 양식", zip(files));
    var r = request("sample", false);
    var result = service.generate(
      new DocumentGenerationService.Request(
        custom.id(),
        r.mode(),
        r.runId(),
        r.title(),
        r.project(),
        r.author(),
        r.reviewNote(),
        false
      )
    );
    assertThat(odsXml(service.download(result.generation().id()))).contains(
      "사용자가 바꾼 고정 문구"
    );
    assertThat(odsXml(service.download(result.generation().id()))).contains("내표지");
    assertThat(result.generation().templateVersion()).isEqualTo(custom.version());
    assertThat(odsXml(templates.read("builtin")))
      .contains("테스트 목적")
      .doesNotContain("사용자가 바꾼 고정 문구");
  }

  @Test
  void brokenAndExternalResourceTemplatesAreRejected() throws Exception {
    assertThatThrownBy(() -> renderer.validate(new byte[] { 1, 2, 3 })).isInstanceOf(
      IllegalArgumentException.class
    );
    var files = unzip(templates.read("builtin"));
    String xml = new String(files.get("content.xml"), StandardCharsets.UTF_8);
    files.put(
      "content.xml",
      xml.replace("STEP_ROW", "REMOVED_STEP_ROW").getBytes(StandardCharsets.UTF_8)
    );
    assertThatThrownBy(() -> renderer.validate(zip(files)))
      .isInstanceOf(IllegalArgumentException.class)
      .hasMessageContaining("STEP_ROW");
    files.put(
      "content.xml",
      "<!DOCTYPE x [<!ENTITY x SYSTEM 'file:///secret'>]><x>&x;</x>".getBytes(
        StandardCharsets.UTF_8
      )
    );
    assertThatThrownBy(() -> renderer.validate(zip(files))).isInstanceOf(
      IllegalArgumentException.class
    );
  }

  @Test
  void completedRunsSurviveRestartAndScreenshotsAloneAreUnverified() throws Exception {
    String id = "20261128T000000Z-aabbccdd";
    var folder = root.resolve("ui-tests").resolve(id);
    Files.createDirectories(folder);
    String md = "---\nstep:\n - {action: screenshot}\n---";
    Files.writeString(folder.resolve("scenario.md"), md);
    var report = new TestReport(parser.parse(md));
    report.status = "passed";
    report.steps.getFirst().status = "passed";
    report.steps.getFirst().report_step_id = ""; // 이전 버전 JSON의 메타데이터 없는 결과도 복원합니다.
    json.writeValue(folder.resolve("result.json").toFile(), report);
    var r = request("ui-test", false);
    var result = service.generate(
      new DocumentGenerationService.Request(
        "builtin",
        r.mode(),
        id,
        r.title(),
        r.project(),
        r.author(),
        "",
        false
      )
    );
    assertThat(result.document().steps().getFirst().status()).isEqualTo("미검증");
    assertThat(result.document().warnings()).isNotEmpty();
    mvc
      .perform(get("/api/ui-tests/runs"))
      .andExpect(status().isOk())
      .andExpect(content().string(org.hamcrest.Matchers.containsString(id)));
  }

  @Test
  void menusUploadGenerationAndDownloadWorkOverHttp() throws Exception {
    mvc
      .perform(get("/document-generation"))
      .andExpect(status().isOk())
      .andExpect(content().string(org.hamcrest.Matchers.containsString("ODS 생성")));
    var input = new MockMultipartFile(
      "file",
      "custom.ods",
      "application/vnd.oasis.opendocument.spreadsheet",
      templates.read("builtin")
    );
    mvc
      .perform(
        multipart("/api/document-generation/templates").file(input).param("title", "수정 양식")
      )
      .andExpect(status().isOk());
    var response = mvc
      .perform(
        post("/api/document-generation/generations")
          .contentType(MediaType.APPLICATION_JSON)
          .content(json.writeValueAsString(request("sample", true)))
      )
      .andExpect(status().isOk())
      .andReturn()
      .getResponse();
    String id = json
      .readTree(response.getContentAsString(StandardCharsets.UTF_8))
      .path("generation")
      .path("id")
      .asText();
    mvc
      .perform(get("/api/document-generation/generations/" + id + "/file"))
      .andExpect(status().isOk())
      .andExpect(content().contentType("application/vnd.oasis.opendocument.spreadsheet"));
    mvc
      .perform(get("/api/document-generation/generations/../file"))
      .andExpect(status().is4xxClientError());
  }
}
