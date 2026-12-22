package com.g01.kb.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

/**
 * 生产环境兜底拦截在线接口文档相关路径。
 * <p>
 * Knife4j 的 doc.html 与 webjars 属于静态资源，仅靠 springdoc/knife4j 开关无法彻底屏蔽，
 * 因此在 prod 环境下统一返回 404。
 */
@Component
@Profile("prod")
public class ProdDocsBlockFilter extends OncePerRequestFilter {

    private static final List<String> BLOCKED_PREFIXES = List.of(
            "/doc.html",
            "/v3/api-docs",
            "/swagger-ui",
            "/swagger-resources",
            "/webjars",
            "/favicon.ico");

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        String path = request.getRequestURI();
        boolean blocked = BLOCKED_PREFIXES.stream().anyMatch(path::startsWith);
        if (!blocked) {
            filterChain.doFilter(request, response);
            return;
        }
        response.setStatus(HttpServletResponse.SC_NOT_FOUND);
        response.setContentType("application/json;charset=UTF-8");
        response.getWriter().write("{\"code\":1004,\"message\":\"资源不存在\",\"data\":null}");
    }
}
