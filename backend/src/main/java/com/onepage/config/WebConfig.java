package com.onepage.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * Web 配置：登录拦截、跨域与上传目录映射
 *
 * <p>本类只负责注册 MVC 全局规则，不包含业务逻辑：
 * ① 对 /api/** 做登录校验；② 放行跨域请求；③ 把上传目录暴露为 /uploads/** 静态资源。</p>
 *
 * @author 邸睿泽
 * @since 1.0.0
 */
@Configuration
public class WebConfig implements WebMvcConfigurer {

    /** 登录态校验拦截器，同时把当前用户 ID 写入 UserContext */
    private final AuthInterceptor authInterceptor;

    /** 图片上传根目录，来自配置项 onepage.storage.upload-dir */
    private final String uploadDir;

    public WebConfig(AuthInterceptor authInterceptor,
                     @Value("${onepage.storage.upload-dir:./data/uploads}") String uploadDir) {
        this.authInterceptor = authInterceptor;
        this.uploadDir = uploadDir;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        // 除登录、注册、用户名校验外，/api/** 全部要求登录。
        // 拦截器会从 Authorization: Bearer <token> 解析 userId 并写入 UserContext，
        // 所以 Controller 里可以直接用 UserContext.get() 拿到当前用户。
        registry.addInterceptor(authInterceptor)
                .addPathPatterns("/api/**")
                .excludePathPatterns(
                        "/api/auth/login",
                        "/api/auth/register",
                        "/api/auth/check-username"
                );
    }

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        // 开发环境走 Vite 代理；直连后端部署时需要这里放行跨域。
        // OPTIONS 预检会被 AuthInterceptor 直接放行，不会误判为未登录。
        registry.addMapping("/api/**")
                .allowedOriginPatterns("*")
                .allowedMethods("GET", "POST", "PUT", "DELETE", "OPTIONS")
                .allowedHeaders("*")
                // 当前 token 放在响应体返回，此头仅为后续扩展保留
                .exposedHeaders("Authorization")
                .maxAge(3600);
    }

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        // 转成绝对路径并归一化，末尾补 "/" 表示这是目录而不是文件。
        // 该映射不在 /api/** 下，因此访问图片不需要登录。
        Path path = Paths.get(uploadDir).toAbsolutePath().normalize();
        String location = path.toUri().toString();
        if (!location.endsWith("/")) {
            location = location + "/";
        }
        registry.addResourceHandler("/uploads/**")
                .addResourceLocations(location);
    }
}
