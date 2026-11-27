package com.kojaeeon.dashboard.database;

import java.io.IOException;
import java.sql.*;

/** DB별 JDBC 연결 방식의 확장 지점입니다. 서비스는 type으로 구현을 선택하고 연결은 사용 후 닫습니다. */
public interface DatabaseConnector {
  String type();
  Connection open(QueryProfile.ConnectionSettings settings) throws SQLException, IOException;
}
