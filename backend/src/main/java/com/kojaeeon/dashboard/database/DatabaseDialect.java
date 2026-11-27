package com.kojaeeon.dashboard.database;

/** 코드 생성에 필요한 DB별 식별자·자료형 규칙의 확장 지점입니다. 새 DB 지원 시 연결 구현과 함께 추가합니다. */
public interface DatabaseDialect {
  String type();

  default String identifier(String name) {
    return "\"" + name + "\"";
  }

  default String qualifiedTable(String name) {
    return java.util.Arrays.stream(name.split("\\."))
      .map(this::identifier)
      .collect(java.util.stream.Collectors.joining("."));
  }

  default String integerJavaType(String type) {
    return "Integer";
  }
}
