package br.com.joshuamaia.datashield.reporting.infrastructure.adapters.out;

import br.com.joshuamaia.datashield.reporting.application.ports.out.DashboardQuery;
import br.com.joshuamaia.datashield.reporting.domain.Dashboard;
import br.com.joshuamaia.datashield.reporting.domain.Dashboard.*;
import br.com.joshuamaia.datashield.shared.domain.ClassificationLevel;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

@Component
class JdbcDashboardQuery implements DashboardQuery {

    private static final String FILTER = " where a.created_at >= :since and (cast(:owner as text) is null or a.owner_id = :owner) ";
    private static final String JOIN = " from analysis a join analysis_summary s on s.analysis_id = a.id ";

    private final JdbcClient jdbc;

    JdbcDashboardQuery(JdbcClient jdbc) { this.jdbc = jdbc; }

    @Override
    public Dashboard load(String ownerId, Instant since) {
        Totals totals = query("select count(*) n, coalesce(sum(s.total),0) f, coalesce(sum(s.confirmed),0) c, coalesce(sum(s.protected_count),0) p,"
                + " coalesce(sum(a.records),0) r, avg(s.initial_risk) i, avg(s.residual_risk) x" + JOIN + FILTER, ownerId, since)
                .query((rs, n) -> new Totals(rs.getLong("n"), rs.getLong("f"), rs.getLong("c"), rs.getLong("p"), rs.getLong("r"), average(rs, "i"), average(rs, "x"))).single();
        List<Day> timeline = query("select (a.created_at at time zone 'UTC')::date d, count(*) n, sum(s.total) f, avg(s.initial_risk) i, avg(s.residual_risk) x"
                + JOIN + FILTER + " group by 1 order by 1", ownerId, since)
                .query((rs, n) -> new Day(rs.getDate("d").toLocalDate(), rs.getLong("n"), rs.getLong("f"), average(rs, "i"), average(rs, "x"))).list();
        List<Recent> recent = query("select a.id, a.source, a.label, a.level, s.total, s.protected_count, s.initial_risk, s.residual_risk, a.created_at"
                + JOIN + FILTER + " order by a.created_at desc limit 8", ownerId, since)
                .query((rs, n) -> new Recent(rs.getObject("id", UUID.class), rs.getString("source"), rs.getString("label"), ClassificationLevel.valueOf(rs.getString("level")),
                        rs.getInt("total"), rs.getInt("protected_count"), rs.getInt("initial_risk"), rs.getInt("residual_risk"),
                        rs.getObject("created_at", OffsetDateTime.class).toInstant())).list();
        List<Count> jobs = query("select a.status k, count(*) n from processing_job a" + FILTER + " group by 1 order by 2 desc", ownerId, since).query(JdbcDashboardQuery::count).list();
        return new Dashboard(totals, breakdown("by_type", ownerId, since), breakdown("by_level", ownerId, since), breakdown("techniques", ownerId, since), jobs, timeline, recent);
    }

    /** {@code column} is always one of the constants above, never user input. */
    private List<Count> breakdown(String column, String ownerId, Instant since) {
        return query("select e.key k, sum(e.value::bigint) n" + JOIN + "cross join lateral jsonb_each_text(s." + column + ") e" + FILTER + "group by 1 order by 2 desc, 1", ownerId, since)
                .query(JdbcDashboardQuery::count).list();
    }

    private JdbcClient.StatementSpec query(String sql, String ownerId, Instant since) {
        return jdbc.sql(sql).param("owner", ownerId, java.sql.Types.VARCHAR).param("since", since.atOffset(ZoneOffset.UTC));
    }

    private static Count count(ResultSet rs, int row) throws SQLException { return new Count(rs.getString("k"), rs.getLong("n")); }

    private static Double average(ResultSet rs, String column) throws SQLException {
        double value = rs.getDouble(column);
        return rs.wasNull() ? null : Math.round(value * 10) / 10.0;
    }
}
