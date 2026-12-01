package com.organization.sso.tokens;

import org.springframework.jdbc.core.JdbcOperations;
import org.springframework.jdbc.core.SqlParameterValue;
import org.springframework.security.oauth2.core.endpoint.OAuth2ParameterNames;
import org.springframework.security.oauth2.core.oidc.endpoint.OidcParameterNames;
import org.springframework.security.oauth2.server.authorization.JdbcOAuth2AuthorizationService;
import org.springframework.security.oauth2.server.authorization.OAuth2Authorization;
import org.springframework.security.oauth2.server.authorization.OAuth2TokenType;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClientRepository;

import java.nio.charset.StandardCharsets;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.sql.Types;
import java.util.Map;
import java.util.ArrayList;
import java.util.List;

public class SqlServerJdbcOAuth2AuthorizationService extends JdbcOAuth2AuthorizationService {

    private static final String COLUMNS = "id, registered_client_id, principal_name, "
            + "authorization_grant_type, authorized_scopes, attributes, state, "
            + "authorization_code_value, authorization_code_issued_at, authorization_code_expires_at,"
            + "authorization_code_metadata, access_token_value, access_token_issued_at, "
            + "access_token_expires_at, access_token_metadata, access_token_type, access_token_scopes, "
            + "oidc_id_token_value, oidc_id_token_issued_at, oidc_id_token_expires_at, "
            + "oidc_id_token_metadata, refresh_token_value, refresh_token_issued_at, "
            + "refresh_token_expires_at, refresh_token_metadata, user_code_value, "
            + "user_code_issued_at, user_code_expires_at, user_code_metadata, device_code_value, "
            + "device_code_issued_at, device_code_expires_at, device_code_metadata";
    private static final String LOAD_SQL = "SELECT " + COLUMNS + " FROM oauth2_authorization WHERE ";

    private final JdbcOperations jdbcOperations;

    public SqlServerJdbcOAuth2AuthorizationService(JdbcOperations jdbcOperations,
                                                   RegisteredClientRepository registeredClientRepository) {
        super(jdbcOperations, registeredClientRepository);
        this.jdbcOperations = jdbcOperations;
        setAuthorizationParametersMapper(new SqlServerAuthorizationParametersMapper());
        patchBinaryColumnMetadata();
    }

    @Override
    public OAuth2Authorization findByToken(String token, OAuth2TokenType tokenType) {
        if (token == null || token.isEmpty()) {
            return null;
        }
        List<SqlParameterValue> parameters = new ArrayList<>();
        String filter;
        if (tokenType == null) {
            filter = "state = ? OR authorization_code_value = ? OR access_token_value = ? OR "
                    + "oidc_id_token_value = ? OR refresh_token_value = ? OR user_code_value = ? OR "
                    + "device_code_value = ?";
            parameters.add(new SqlParameterValue(Types.VARCHAR, token));
            for (int i = 0; i < 6; i++) {
                parameters.add(binary(token));
            }
        } else if (OAuth2ParameterNames.STATE.equals(tokenType.getValue())) {
            filter = "state = ?";
            parameters.add(new SqlParameterValue(Types.VARCHAR, token));
        } else if (OAuth2ParameterNames.CODE.equals(tokenType.getValue())) {
            filter = "authorization_code_value = ?";
            parameters.add(binary(token));
        } else if (OAuth2TokenType.ACCESS_TOKEN.equals(tokenType)) {
            filter = "access_token_value = ?";
            parameters.add(binary(token));
        } else if (OidcParameterNames.ID_TOKEN.equals(tokenType.getValue())) {
            filter = "oidc_id_token_value = ?";
            parameters.add(binary(token));
        } else if (OAuth2TokenType.REFRESH_TOKEN.equals(tokenType)) {
            filter = "refresh_token_value = ?";
            parameters.add(binary(token));
        } else if (OAuth2ParameterNames.USER_CODE.equals(tokenType.getValue())) {
            filter = "user_code_value = ?";
            parameters.add(binary(token));
        } else if (OAuth2ParameterNames.DEVICE_CODE.equals(tokenType.getValue())) {
            filter = "device_code_value = ?";
            parameters.add(binary(token));
        } else {
            return null;
        }
        List<OAuth2Authorization> results = jdbcOperations.query(
                LOAD_SQL + filter,
                getAuthorizationRowMapper(),
                (Object[]) parameters.toArray(new SqlParameterValue[0]));
        return results.isEmpty() ? null : results.get(0);
    }


    @SuppressWarnings("unchecked")
    private static synchronized void patchBinaryColumnMetadata() {
        try {
            Field mapField = JdbcOAuth2AuthorizationService.class.getDeclaredField("columnMetadataMap");
            mapField.setAccessible(true);
            Map<String, Object> metadataMap = (Map<String, Object>) mapField.get(null);
            Class<?> metadataClass = Class.forName(
                    "org.springframework.security.oauth2.server.authorization.JdbcOAuth2AuthorizationService$ColumnMetadata");
            Constructor<?> constructor = metadataClass.getDeclaredConstructor(String.class, int.class);
            constructor.setAccessible(true);
            Field nameField = metadataClass.getDeclaredField("columnName");
            nameField.setAccessible(true);
            for (Map.Entry<String, Object> entry : metadataMap.entrySet()) {
                String columnName = (String) nameField.get(entry.getValue());
                entry.setValue(constructor.newInstance(columnName, Types.BLOB));
            }
        } catch (ReflectiveOperationException ex) {
            throw new IllegalStateException("Could not adapt OAuth2 authorization column metadata", ex);
        }
    }
    private static SqlParameterValue binary(String token) {
        return new SqlParameterValue(Types.VARBINARY, token.getBytes(StandardCharsets.UTF_8));
    }
}
