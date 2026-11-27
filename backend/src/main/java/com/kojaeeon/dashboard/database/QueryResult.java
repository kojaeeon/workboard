package com.kojaeeon.dashboard.database;

import java.util.*;

/** DB 조회의 컬럼 자료형·행 데이터·생성 설정을 함께 전달하는 결과 모델입니다. 이 스냅샷으로 SQL 재실행 없이 코드를 생성합니다. */
public record QueryResult(
  String id,
  String title,
  String databaseType,
  List<Column> columns,
  List<Map<String, Object>> rows,
  boolean truncated,
  long elapsedMs,
  QueryProfile.WorkItem workItem,
  QueryProfile.GenerationSettings codegen
) {
  public record Column(
    String key,
    String label,
    int jdbcType,
    String typeName,
    boolean nullable,
    int precision,
    int scale
  ) {}

  public QueryResult {
    columns = List.copyOf(columns);
    rows = rows
      .stream()
      .map(row -> Collections.unmodifiableMap(new LinkedHashMap<>(row)))
      .toList();
  }
}
