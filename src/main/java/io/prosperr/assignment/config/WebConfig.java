package io.prosperr.assignment.config;

import io.prosperr.assignment.api.ApiKeyInterceptor;
import io.prosperr.assignment.api.ApiPaths;
import io.prosperr.assignment.service.UserService;
import io.prosperr.assignment.web.StillSignedIn;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class WebConfig implements WebMvcConfigurer {

    private final AssignmentProperties properties;

    private final UserService users;

    public WebConfig(AssignmentProperties properties, UserService users) {
        this.properties = properties;
        this.users = users;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new ApiKeyInterceptor(properties.mainAppApiKey())).addPathPatterns(ApiPaths.ALL);
        registry.addInterceptor(new StillSignedIn(users)).excludePathPatterns(ApiPaths.ALL);
    }
}
