package com.kojaeeon.dashboard.database;

import org.springframework.stereotype.Component;

/** DB2 LUW 코드 생성 규칙입니다. 식별자 인용과 정수 자료형 해석 등 DB별 차이를 분리합니다. */
@Component
public class Db2Dialect implements DatabaseDialect {

  public String type() {
    return "db2";
  }

  @Override
  public String identifier(String name) {
    return DatabaseDialect.super.identifier(name.toUpperCase(java.util.Locale.ROOT));
  }
}
