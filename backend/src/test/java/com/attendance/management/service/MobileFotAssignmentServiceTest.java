package com.attendance.management.service;

import com.attendance.management.dto.MobileFarmerMeetingDto;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;

import java.sql.ResultSet;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class MobileFotAssignmentServiceTest {

    private final JdbcTemplate jdbc = mock(JdbcTemplate.class);
    private final MobileFotAssignmentService service = new MobileFotAssignmentService(jdbc);

    @Test
    void returnsTheAssignedL4FotOnly() throws Exception {
        ResultSet rs = mock(ResultSet.class);
        when(rs.getString("L4Id")).thenReturn("L400134");
        when(rs.getString("L4Name")).thenReturn("Akluj");
        when(rs.getString("L1Id")).thenReturn("L1001");
        when(rs.getString("L1Name")).thenReturn("India");
        when(rs.getString("L2Id")).thenReturn("L2002");
        when(rs.getString("L2Name")).thenReturn("West 1");
        when(rs.getString("L3Id")).thenReturn("L30015");
        when(rs.getString("L3Name")).thenReturn("Solapur");

        when(jdbc.query(anyString(), any(RowMapper.class), eq("1WZ012"), eq("TE000001")))
                .thenAnswer(invocation -> {
                    RowMapper<?> mapper = invocation.getArgument(1);
                    return List.of(mapper.mapRow(rs, 0));
                });

        List<MobileFarmerMeetingDto.FotOption> result =
                service.assignedFots("1WZ012", "TE000001");

        assertThat(result).hasSize(1);
        assertThat(result.get(0).id()).isEqualTo("L400134");
        assertThat(result.get(0).name()).isEqualTo("Akluj");
        assertThat(service.isAssigned("1WZ012", "TE000001", "L400134")).isTrue();
    }

    @Test
    void returnsNoFotWhenTheUserHasNoSalesAreaAssignment() {
        when(jdbc.query(anyString(), any(RowMapper.class), eq("BDB008"), eq("TE000001")))
                .thenReturn(List.of());

        assertThat(service.assignedFots("BDB008", "TE000001")).isEmpty();
        assertThat(service.isAssigned("BDB008", "TE000001", "L400134")).isFalse();
    }
}
