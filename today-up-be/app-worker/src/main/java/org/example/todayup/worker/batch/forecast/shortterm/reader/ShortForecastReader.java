package org.example.todayup.worker.batch.forecast.shortterm.reader;

import java.util.Map;
import javax.sql.DataSource;
import org.example.todayup.worker.batch.forecast.shortterm.dto.ForecastGrid;
import org.springframework.batch.core.configuration.annotation.StepScope;
import org.springframework.batch.infrastructure.item.database.JdbcPagingItemReader;
import org.springframework.batch.infrastructure.item.database.Order;
import org.springframework.batch.infrastructure.item.database.PagingQueryProvider;
import org.springframework.batch.infrastructure.item.database.support.SqlPagingQueryProviderFactoryBean;
import org.springframework.stereotype.Component;

@Component
@StepScope
public class ShortForecastReader extends JdbcPagingItemReader<ForecastGrid> {

    private static final int PAGE_SIZE = 20;

    public ShortForecastReader(DataSource dataSource) {
        super(dataSource, queryProvider(dataSource));

        setName("shortForecastReader");
        setPageSize(PAGE_SIZE);
        setFetchSize(PAGE_SIZE);
        setRowMapper((resultSet, rowNumber) -> new ForecastGrid(
                resultSet.getInt("id"),
                resultSet.getInt("x"),
                resultSet.getInt("y")
        ));

    }

    private static PagingQueryProvider queryProvider(DataSource dataSource) {
        try {
            SqlPagingQueryProviderFactoryBean factory = new SqlPagingQueryProviderFactoryBean();
            factory.setDataSource(dataSource);
            factory.setSelectClause("distinct id, x, y");
            factory.setFromClause("""
                    from (
                        select g.id, g.x, g.y from grid g
                        inner join course_point cp on g.id = cp.grid_id
                        union all
                        select g.id, g.x, g.y from grid g
                        inner join mountain m on g.id = m.grid_id
                    ) as forecast_grid
                    """);
            factory.setSortKeys(Map.of("id", Order.ASCENDING));
            return factory.getObject();
        } catch (Exception exception) {
            throw new IllegalStateException("Failed to create short forecast paging query provider.", exception);
        }
    }
}
