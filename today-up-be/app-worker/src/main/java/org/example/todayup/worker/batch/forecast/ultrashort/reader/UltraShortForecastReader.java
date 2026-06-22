package org.example.todayup.worker.batch.forecast.ultrashort.reader;


import org.example.todayup.worker.batch.forecast.shortterm.dto.ForecastGrid;
import org.springframework.batch.core.configuration.annotation.StepScope;
import org.springframework.batch.infrastructure.item.database.JdbcPagingItemReader;
import org.springframework.batch.infrastructure.item.database.Order;
import org.springframework.batch.infrastructure.item.database.PagingQueryProvider;
import org.springframework.batch.infrastructure.item.database.support.SqlPagingQueryProviderFactoryBean;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.util.Map;

@Component
@StepScope
public class UltraShortForecastReader extends JdbcPagingItemReader<ForecastGrid> {

    private static final int PAGE_SIZE = 20;

    public UltraShortForecastReader(DataSource dataSource) {
        super(dataSource, queryProvider(dataSource));

        setName("UltraShortForecastReader");
        setPageSize(PAGE_SIZE);
        setFetchSize(PAGE_SIZE);
        setRowMapper((resultSet, rowNumber) -> new ForecastGrid(
                resultSet.getInt("id"),
                resultSet.getInt("x"),
                resultSet.getInt("y")
        ));

    }

    private static PagingQueryProvider queryProvider(DataSource dataSource) {
        try{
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
        } catch (Exception e){
            throw new IllegalStateException("초단기 페이징 쿼리 생성 실패", e);
        }
    }


}
