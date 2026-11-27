package com.kojaeeon.dashboard.documentgen;

import com.kojaeeon.dashboard.automation.*;
import java.io.IOException;
import java.util.*;
import org.springframework.stereotype.Component;

/** UI 실행 결과를 문서 모델로 정규화합니다. 이전 버전의 결과에는 저장된 시나리오의 구간 정보를 보완합니다. */
@Component
public class UiTestDocumentSource {

  private final UiTestRuns runs;
  private final ScenarioParser parser;

  public UiTestDocumentSource(UiTestRuns runs, ScenarioParser parser) {
    this.runs = runs;
    this.parser = parser;
  }

  public record Data(
    String runId,
    String source,
    String status,
    List<TestReport.StepResult> actions,
    Set<String> available,
    List<String> warnings
  ) {}

  public Data load(String mode, String runId) throws IOException {
    if ("static".equals(mode)) return new Data(
      "",
      "정적 문서",
      "해당 없음",
      List.of(),
      Set.of(),
      List.of()
    );
    if ("sample".equals(mode)) return sample();
    if (!"ui-test".equals(mode)) throw new IllegalArgumentException(
      "문서 데이터 유형을 선택하세요."
    );
    var snapshot = runs.snapshot(runId);
    if (snapshot.running()) throw new IllegalArgumentException(
      "진행 중인 실행은 완료 후 문서로 만드세요."
    );
    var warnings = new ArrayList<String>();
    var actions = snapshot.steps();
    if (actions.stream().anyMatch(s -> s.report_step_id == null || s.report_step_id.isBlank())) {
      try {
        var planned = new TestReport(parser.parse(runs.scenario(runId))).steps;
        if (planned.size() != actions.size()) throw new IllegalArgumentException("동작 수 불일치");
        for (int i = 0; i < actions.size(); i++) {
          var old = actions.get(i);
          var plan = planned.get(i);
          old.case_id = plan.case_id;
          old.case_title = plan.case_title;
          old.precondition = plan.precondition;
          old.report_step_id = plan.report_step_id;
          old.report_step_title = plan.report_step_title;
          old.report_order = plan.report_order;
          old.expected = plan.expected;
        }
        warnings.add("이전 버전 결과에 저장된 시나리오의 케이스·보고 단계 정보를 보완했습니다.");
      } catch (IOException | IllegalArgumentException e) {
        for (var action : actions) {
          action.case_id = "TC-001";
          action.case_title = snapshot.title();
          action.report_step_id = "LEGACY-01";
          action.report_step_title = "기존 실행 결과";
          action.report_order = 1;
        }
        warnings.add("케이스 정보를 복원하지 못해 전체 실행을 하나의 보고 단계로 묶었습니다.");
      }
    }
    // 이전 실행도 스크린샷의 동작 번호와 실패 동작을 통해 증적을 연결할 수 있습니다.
    for (var action : actions) {
      action.artifacts =
        action.artifacts == null ? new ArrayList<>() : new ArrayList<>(action.artifacts);
      String file = "%03d-screenshot.png".formatted(action.number);
      if (
        "screenshot".equals(action.action) &&
        "passed".equals(action.status) &&
        snapshot.files().contains(file) &&
        !action.artifacts.contains(file)
      ) action.artifacts.add(file);
      if (
        "failed".equals(action.status) &&
        snapshot.files().contains("failure.png") &&
        !action.artifacts.contains("failure.png")
      ) action.artifacts.add("failure.png");
    }
    return new Data(
      runId,
      "UI 테스트",
      label(snapshot.status()),
      actions,
      Set.copyOf(snapshot.files()),
      warnings
    );
  }

  public static String label(String status) {
    return switch (Objects.requireNonNullElse(status, "")) {
      case "passed" -> "성공";
      case "failed" -> "실패";
      case "skipped" -> "건너뜀";
      case "cancelled" -> "중지";
      case "pending", "starting" -> "대기";
      case "running" -> "실행 중";
      default -> "미검증";
    };
  }

  public DocumentModel model(DocumentGenerationService.Request request, String date)
    throws IOException {
    var data = load(request.mode(), request.runId());
    var groups = new LinkedHashMap<String, List<TestReport.StepResult>>();
    for (var action : data.actions())
      groups.computeIfAbsent(action.report_step_id, k -> new ArrayList<>()).add(action);
    var steps = new ArrayList<DocumentModel.StepRow>();
    var evidence = new ArrayList<DocumentModel.Evidence>();
    var usedFiles = new HashSet<String>();
    var actions = new ArrayList<DocumentModel.ActionRow>();
    for (var action : data.actions())
      actions.add(
        new DocumentModel.ActionRow(
          action.number,
          action.case_id,
          action.report_step_id,
          action.action,
          action.target,
          label(action.status),
          action.duration_ms,
          request.includeEvidence()
            ? action.artifacts.stream().filter(data.available()::contains).toList()
            : List.of(),
          action.error
        )
      );
    for (var group : groups.values()) {
      var first = group.getFirst();
      var ids = new ArrayList<String>();
      if (request.includeEvidence()) for (var action : group)
        for (String file : action.artifacts) {
          if (
            !file.endsWith(".png") || !data.available().contains(file) || !usedFiles.add(file)
          ) continue;
          String id = "EV-%03d".formatted(evidence.size() + 1);
          evidence.add(
            new DocumentModel.Evidence(
              id,
              first.case_id,
              first.report_step_id,
              file,
              file.equals("failure.png") ? "검증 실패 시 자동 촬영" : "보고 단계 촬영"
            )
          );
          ids.add(id);
        }
      long assertions = group
        .stream()
        .filter(
          s -> s.action.startsWith("assert_") && !Set.of("skipped", "pending").contains(s.status)
        )
        .count();
      String status = status(group);
      String actual = group
        .stream()
        .filter(s -> "failed".equals(s.status))
        .map(s -> s.error)
        .filter(Objects::nonNull)
        .filter(s -> !s.isBlank())
        .findFirst()
        .orElse(
          status.equals("성공")
            ? "검증 " + assertions + "건 성공"
            : status.equals("미검증")
              ? "실행 완료 · 검증 동작 없음"
              : status
        );
      steps.add(
        new DocumentModel.StepRow(
          first.case_id,
          first.report_order,
          first.report_step_id,
          first.report_step_title,
          Objects.requireNonNullElse(first.expected, ""),
          actual,
          status,
          group
            .stream()
            .mapToLong(s -> s.duration_ms)
            .sum(),
          first.number + "~" + group.getLast().number,
          ids,
          assertions
        )
      );
    }
    var cases = new ArrayList<DocumentModel.CaseRow>();
    var caseIds = new LinkedHashSet<String>();
    data.actions().forEach(s -> caseIds.add(s.case_id));
    for (String id : caseIds) {
      var subset = steps
        .stream()
        .filter(s -> s.caseId().equals(id))
        .toList();
      var first = data
        .actions()
        .stream()
        .filter(s -> s.case_id.equals(id))
        .findFirst()
        .orElseThrow();
      cases.add(
        new DocumentModel.CaseRow(
          id,
          first.case_title,
          first.precondition,
          aggregate(subset.stream().map(DocumentModel.StepRow::status).toList()),
          subset.size(),
          subset.stream().mapToLong(DocumentModel.StepRow::assertions).sum(),
          subset.stream().mapToLong(DocumentModel.StepRow::durationMs).sum()
        )
      );
    }
    return new DocumentModel(
      request.title(),
      request.project(),
      request.author(),
      date,
      data.runId(),
      data.source(),
      data.status(),
      request.reviewNote(),
      cases,
      steps,
      actions,
      evidence,
      data.warnings()
    );
  }

  private String status(List<TestReport.StepResult> actions) {
    if (actions.stream().anyMatch(s -> "failed".equals(s.status))) return "실패";
    if (actions.stream().anyMatch(s -> "cancelled".equals(s.status))) return "중지";
    if (
      actions.stream().allMatch(s -> Set.of("skipped", "pending").contains(s.status))
    ) return "건너뜀";
    if (actions.stream().anyMatch(s -> !"passed".equals(s.status))) return "일부 미실행";
    return actions.stream().anyMatch(s -> s.action.startsWith("assert_")) ? "성공" : "미검증";
  }

  private String aggregate(List<String> statuses) {
    for (String state : List.of("실패", "중지", "일부 미실행", "미검증"))
      if (statuses.contains(state)) return state;
    if (statuses.stream().allMatch("건너뜀"::equals)) return "건너뜀";
    if (statuses.contains("건너뜀")) return "일부 미실행";
    return "성공";
  }

  private Data sample() throws IOException {
    String md;
    try (
      var input = new org.springframework.core.io.ClassPathResource(
        "examples/ui-test-report.md"
      ).getInputStream()
    ) {
      md = new String(input.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
    }
    var report = new TestReport(parser.parse(md));
    for (var action : report.steps) {
      action.status = action.number < 7 ? "passed" : action.number == 7 ? "failed" : "skipped";
      action.duration_ms = action.number < 7 ? 150 : action.number == 7 ? 10000 : 0;
      if (action.number == 7) {
        action.error = "예시: 로그인 완료 요소를 제한 시간 안에 찾지 못했습니다.";
        action.artifacts.add("failure.png");
      }
      if (action.number == 3) action.artifacts.add("003-screenshot.png");
    }
    return new Data(
      "DEMO",
      "예시 데이터 · 실제 실행 아님",
      "실패",
      report.steps,
      Set.of("003-screenshot.png", "failure.png"),
      List.of("예시 결과와 예시 이미지를 사용합니다. 실제 실행 결과가 아닙니다.")
    );
  }

  public byte[] image(String runId, String file) throws IOException {
    if ("DEMO".equals(runId)) {
      String name = file.equals("failure.png") ? "evidence-failure.png" : "evidence-login.png";
      try (
        var input = new org.springframework.core.io.ClassPathResource(
          "documentgen/" + name
        ).getInputStream()
      ) {
        return input.readAllBytes();
      }
    }
    var path = runs.file(runId, file);
    if (java.nio.file.Files.size(path) > 4 * 1024 * 1024) throw new IllegalArgumentException(
      "증적 이미지는 4MB 이하로 사용하세요."
    );
    return java.nio.file.Files.readAllBytes(path);
  }
}
