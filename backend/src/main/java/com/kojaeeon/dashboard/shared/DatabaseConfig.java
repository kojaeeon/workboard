package com.kojaeeon.dashboard.shared;

import java.nio.file.Files;
import java.nio.file.Path;
import javax.sql.DataSource;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;

/** 대시보드 저장용 SQLite DataSource를 만듭니다. 시작 시 폴더와 누락된 테이블을 준비하며 외부 DB 조회 연결과는 별개입니다. */
@Configuration
public class DatabaseConfig {

  @Bean
  DataSource dataSource(@Value("${dashboard.db-path}") String file) throws Exception {
    Path path = Path.of(file).toAbsolutePath().normalize();
    Files.createDirectories(path.getParent());
    var source = new DriverManagerDataSource(
      "jdbc:sqlite:" + path + "?busy_timeout=10000&foreign_keys=on"
    );
    source.setDriverClassName("org.sqlite.JDBC");
    // 멱등 SQL로 누락된 테이블·인덱스를 생성합니다. 기존 테이블을 삭제하거나 버전별로 변경하는 마이그레이션은 아닙니다.
    new ResourceDatabasePopulator(
      new ClassPathResource("db/migration/V001__dashboard.sql")
    ).execute(source);
    return source;
  }
}
