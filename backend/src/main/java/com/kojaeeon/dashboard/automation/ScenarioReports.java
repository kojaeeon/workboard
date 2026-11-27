package com.kojaeeon.dashboard.automation;

import java.util.*;

/** 시나리오 순서로 케이스와 업무 단계의 동작 범위를 미리 확정합니다. 실행 성공 여부로 구간을 추측하지 않습니다. */
public final class ScenarioReports {

  private ScenarioReports() {}

  public record Segment(
    String caseId,
    String caseTitle,
    String precondition,
    int order,
    String id,
    String title,
    String expected,
    int from,
    int to
  ) {}

  public static List<Segment> plan(ScenarioParser.Scenario scenario) {
    var result = new ArrayList<Segment>();
    var usedCases = new HashSet<String>();
    var usedReports = new HashSet<String>();
    String active = scenario.cases().isEmpty() ? "TC-001" : "";
    int start = 0;
    for (int i = 0; i <= scenario.steps().size(); i++) {
      String declared = i == scenario.steps().size() ? "" : scenario.steps().get(i).caseId();
      if (i == 0 && !declared.isEmpty()) active = declared;
      boolean end = i == scenario.steps().size();
      boolean change = !end && !declared.isEmpty() && !declared.equals(active);
      if (end || change) {
        if (i > start) {
          if (active.isEmpty()) throw new IllegalArgumentException("첫 동작에 case를 지정하세요.");
          if (!usedCases.add(active)) throw new IllegalArgumentException(
            "케이스는 연속된 블록으로 작성하세요: " + active
          );
          var definition = scenario.cases().get(active);
          if (!scenario.cases().isEmpty() && definition == null) throw new IllegalArgumentException(
            "cases에 없는 케이스입니다: " + active
          );
          int cursor = start,
            order = 0;
          for (int j = start; j < i; j++) {
            var report = scenario.steps().get(j).report();
            if (report == null) continue;
            if (!usedReports.add(report.id())) throw new IllegalArgumentException(
              "중복 보고 단계 ID: " + report.id()
            );
            result.add(
              segment(
                active,
                definition,
                scenario.title(),
                ++order,
                report.id(),
                report.title(),
                report.expected(),
                cursor,
                j
              )
            );
            cursor = j + 1;
          }
          if (cursor < i) {
            String id = active + "-AUTO-" + (order + 1);
            if (!usedReports.add(id)) throw new IllegalArgumentException(
              "자동 보고 단계 ID와 중복됩니다: " + id
            );
            result.add(
              segment(
                active,
                definition,
                scenario.title(),
                ++order,
                id,
                order == 1 ? "실행 결과" : "후속 동작",
                "",
                cursor,
                i - 1
              )
            );
          }
        }
        start = i;
        active = declared;
      }
    }
    return List.copyOf(result);
  }

  private static Segment segment(
    String caseId,
    ScenarioParser.CaseDefinition definition,
    String title,
    int order,
    String id,
    String stepTitle,
    String expected,
    int from,
    int to
  ) {
    return new Segment(
      caseId,
      definition == null ? title : definition.title(),
      definition == null ? "" : definition.precondition(),
      order,
      id,
      stepTitle,
      expected,
      from + 1,
      to + 1
    );
  }
}
