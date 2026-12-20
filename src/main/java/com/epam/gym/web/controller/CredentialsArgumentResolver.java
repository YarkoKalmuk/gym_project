package com.epam.gym.web.controller;

import com.epam.gym.model.Credentials;
import org.springframework.core.MethodParameter;
import org.springframework.http.HttpHeaders;
import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

public class CredentialsArgumentResolver implements HandlerMethodArgumentResolver {
    @Override
    public boolean supportsParameter(MethodParameter parameter) {
        return parameter.hasParameterAnnotation(CurrentCredentials.class)
                && parameter.getParameterType() == Credentials.class;
    }

    @Override
    public Credentials resolveArgument(MethodParameter parameter, ModelAndViewContainer container,
                                       NativeWebRequest request, WebDataBinderFactory binderFactory)
            throws MissingRequestHeaderException {
        String authorization = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (authorization == null) {
            throw new MissingRequestHeaderException(HttpHeaders.AUTHORIZATION, parameter);
        }
        return RestCredentials.fromAuthorization(authorization);
    }
}
