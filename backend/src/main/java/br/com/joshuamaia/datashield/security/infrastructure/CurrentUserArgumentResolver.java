package br.com.joshuamaia.datashield.security.infrastructure;

import br.com.joshuamaia.datashield.shared.application.CurrentUser;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.MethodParameter;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.util.List;

/** Lets controllers declare a {@link CurrentUser} parameter instead of touching the security context. */
@Configuration
class CurrentUserArgumentResolver implements HandlerMethodArgumentResolver, WebMvcConfigurer {

    @Override public void addArgumentResolvers(List<HandlerMethodArgumentResolver> resolvers) { resolvers.add(this); }

    @Override public boolean supportsParameter(MethodParameter parameter) { return parameter.getParameterType() == CurrentUser.class; }

    @Override
    public CurrentUser resolveArgument(MethodParameter parameter, ModelAndViewContainer container, NativeWebRequest request, WebDataBinderFactory binder) {
        CurrentUser user = JwtUsers.from(SecurityContextHolder.getContext().getAuthentication());
        if (user == null) throw new IllegalStateException("The endpoint requires an authenticated user");
        return user;
    }
}
