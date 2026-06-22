package org.example.todayup.worker.batch.forecast.mountain.reader;

import java.util.Map;
import javax.sql.DataSource;
import org.example.todayup.worker.batch.forecast.mountain.dto.MountainForecastTarget;
import org.springframework.batch.core.configuration.annotation.StepScope;
import org.springframework.batch.infrastructure.item.database.JdbcPagingItemReader;
import org.springframework.batch.infrastructure.item.database.Order;
import org.springframework.batch.infrastructure.item.database.PagingQueryProvider;
import org.springframework.batch.infrastructure.item.database.support.SqlPagingQueryProviderFactoryBean;
import org.springframework.stereotype.Component;

@Component
@StepScope
public class MountainForecastReader extends JdbcPagingItemReader<MountainForecastTarget> {

    private static final int PAGE_SIZE = 20;

    public MountainForecastReader(DataSource dataSource) {
        super(dataSource, queryProvider(dataSource));

        setName("mountainForecastReader");
        setPageSize(PAGE_SIZE);
        setFetchSize(PAGE_SIZE);
        setRowMapper((resultSet, rowNumber) -> new MountainForecastTarget(
                resultSet.getLong("mountain_id"),
                resultSet.getInt("mountain_code"),
                resultSet.getInt("grid_id")
        ));
    }

    private static PagingQueryProvider queryProvider(DataSource dataSource) {
        try {
            SqlPagingQueryProviderFactoryBean factory = new SqlPagingQueryProviderFactoryBean();
            factory.setDataSource(dataSource);
            factory.setSelectClause("m.id as mountain_id, m.code as mountain_code, m.grid_id as grid_id");
            factory.setFromClause("from mountain m");
            factory.setWhereClause("where m.grid_id is not null");
            factory.setSortKeys(Map.of("mountain_id", Order.ASCENDING));
            return factory.getObject();
        } catch (Exception exception) {
            throw new IllegalStateException("Failed to create mountain forecast paging query provider.", exception);
        }
    }
}
