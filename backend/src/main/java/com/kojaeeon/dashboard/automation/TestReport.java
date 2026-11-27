package com.kojaeeon.dashboard.automation;

import java.util.*;

/** UI 테스트 전체 상태와 단계별 결과를 담습니다. 상태가 바뀔 때마다 ReportFiles가 완성된 JSON 스냅샷으로 저장합니다. */
public class TestReport {

  public String title;
  public String status = "starting";
  public String error = "";
  public List<StepResult> steps;

  public static class StepResult {

    public int number;
    public String action,
      target,
      status = "pending",
      strategy = "",
      error = "";
    public long duration_ms;
    public String case_id = "", case_title = "", precondition = "", report_step_id = "",
      report_step_title = "", expected = "";
    public int report_order;
    public List<String> artifacts = new ArrayList<>();

    public StepResult() {}

    public StepResult(int number, ScenarioParser.Step step) {
      this.number = number;
      action = step.action();
      target = step.target();
    }
  }

  public TestReport() {}

  public TestReport(ScenarioParser.Scenario scenario) {
    title = scenario.title();
    steps = new ArrayList<>();
    for (int i = 0; i < scenario.steps().size(); i++) steps.add(
      new StepResult(i + 1, scenario.steps().get(i))
    );
    for (var segment : ScenarioReports.plan(scenario)) {
      for (int number = segment.from(); number <= segment.to(); number++) {
        var step = steps.get(number - 1);
        step.case_id = segment.caseId();
        step.case_title = segment.caseTitle();
        step.precondition = segment.precondition();
        step.report_step_id = segment.id();
        step.report_step_title = segment.title();
        step.expected = segment.expected();
        step.report_order = segment.order();
      }
    }
  }
}
