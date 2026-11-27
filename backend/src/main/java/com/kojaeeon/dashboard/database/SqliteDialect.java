package com.kojaeeon.dashboard.database;

import org.springframework.stereotype.Component;

/** SQLite 코드 생성 규칙입니다. 테이블 식별자와 정수 자료형을 생성 코드에 맞게 해석합니다. */
@Component
public class SqliteDialect implements DatabaseDialect {

  public String type() {
    return "sqlite";
  }

  @Override
  public String integerJavaType(String type) {
    return java.util.Set.of("INTEGER", "INT").contains(type) ? "Long" : "Integer";
  }
}
