package com.organization.sso.tokens;

import org.springframework.jdbc.core.SqlParameterValue;
import org.springframework.security.oauth2.server.authorization.JdbcOAuth2AuthorizationService;
import org.springframework.security.oauth2.server.authorization.OAuth2Authorization;

import java.nio.charset.StandardCharsets;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import java.util.function.Function;

public class SqlServerAuthorizationParametersMapper
        implements Function<OAuth2Authorization, List<SqlParameterValue>> {

    private final JdbcOAuth2AuthorizationService.OAuth2AuthorizationParametersMapper delegate =
            new JdbcOAuth2AuthorizationService.OAuth2AuthorizationParametersMapper();

    @Override
    public List<SqlParameterValue> apply(OAuth2Authorization authorization) {
        return delegate.apply(authorization).stream()
                .map(SqlServerAuthorizationParametersMapper::adaptBinaryParameter)
                .collect(Collectors.toCollection(ArrayList::new));
    }

    private static SqlParameterValue adaptBinaryParameter(SqlParameterValue parameter) {
        if (parameter.getValue() instanceof String value && isBinary(parameter.getSqlType())) {
            return new SqlParameterValue(Types.BLOB, value.getBytes(StandardCharsets.UTF_8));
        }
        return parameter;
    }

    private static boolean isBinary(int sqlType) {
        return sqlType == Types.BINARY || sqlType == Types.VARBINARY
                || sqlType == Types.LONGVARBINARY;
    }
}
