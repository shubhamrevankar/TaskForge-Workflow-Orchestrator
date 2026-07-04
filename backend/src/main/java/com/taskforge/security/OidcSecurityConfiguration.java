package com.taskforge.security;
import org.springframework.beans.factory.annotation.Value;import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;import org.springframework.context.annotation.Bean;import org.springframework.context.annotation.Configuration;import org.springframework.security.oauth2.jwt.JwtDecoders;import org.springframework.security.oauth2.jwt.JwtDecoder;
@Configuration(proxyBeanMethods=false) @ConditionalOnExpression("'${taskforge.security.oidc.issuer-uri:}' != ''")
public class OidcSecurityConfiguration{@Bean JwtDecoder taskforgeJwtDecoder(@Value("${taskforge.security.oidc.issuer-uri}")String issuer){return JwtDecoders.fromIssuerLocation(issuer);}}
