package com.kojaeeon.dashboard.documentgen;

import java.util.List;

/** 미리보기·ODS가 공유하는 문서 스냅샷입니다. 실행 원본이나 비밀번호 입력값은 포함하지 않습니다. */
public record DocumentModel(
  String title,
  String project,
  String author,
  String date,
  String runId,
  String source,
  String status,
  String reviewNote,
  List<CaseRow> cases,
  List<StepRow> steps,
  List<ActionRow> actions,
  List<Evidence> evidence,
  List<String> warnings
) {
  public record CaseRow(
    String id,
    String title,
    String precondition,
    String status,
    int stepCount,
    long assertions,
    long durationMs
  ) {}

  public record StepRow(
    String caseId,
    int order,
    String id,
    String title,
    String expected,
    String actual,
    String status,
    long durationMs,
    String actionRange,
    List<String> evidenceIds,
    long assertions
  ) {}

  public record ActionRow(
    int number,
    String caseId,
    String stepId,
    String action,
    String target,
    String status,
    long durationMs,
    List<String> artifacts,
    String error
  ) {}

  public record Evidence(String id, String caseId, String stepId, String file, String caption) {}
}
