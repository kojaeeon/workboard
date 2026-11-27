package com.kojaeeon.dashboard.shared;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/** 서버의 이미지 폴더를 정적 리소스 URL에 연결합니다. 화면에서 사용하는 이미지 경로 설정을 담당합니다. */
@Configuration
public class StaticFilesConfig implements WebMvcConfigurer {

  private final Path images;

  public StaticFilesConfig(@Value("${DASHBOARD_IMAGES_PATH:images}") String images)
    throws IOException {
    this.images = Path.of(images).toAbsolutePath().normalize();
    Files.createDirectories(this.images);
  }

  @Override
  public void addResourceHandlers(ResourceHandlerRegistry registry) {
    registry.addResourceHandler("/images/**").addResourceLocations(images.toUri().toString());
  }
}
