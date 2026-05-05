package com.labor.edu.config;

import com.labor.edu.filter.AuthInterceptor;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
@RequiredArgsConstructor
public class WebConfig implements WebMvcConfigurer {

    private final AuthInterceptor authInterceptor;

    @Value("${labor.upload.dir}")
    private String uploadDir;

    @Override
    public void addInterceptors(InterceptorRegistry r) {
        r.addInterceptor(authInterceptor)
         .addPathPatterns("/**")
         .excludePathPatterns(
             "/auth/login",
             "/auth/dev-login",
             "/auth/login-password",
             "/auth/register",
             "/checkin/qr/image",
             "/files/**",
             "/error"
         );
    }

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry r) {
        r.addResourceHandler("/files/**")
         .addResourceLocations("file:" + uploadDir + "/");
    }

    @Override
    public void addCorsMappings(CorsRegistry r) {
        r.addMapping("/**")
         .allowedOriginPatterns("*")
         .allowedMethods("*")
         .allowedHeaders("*")
         .allowCredentials(true);
    }
}
