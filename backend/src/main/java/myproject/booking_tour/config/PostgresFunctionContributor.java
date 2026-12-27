package myproject.booking_tour.config;

import org.hibernate.boot.model.FunctionContributions;
import org.hibernate.boot.model.FunctionContributor;
import org.hibernate.type.StandardBasicTypes;

public class PostgresFunctionContributor implements FunctionContributor {
    @Override
    public void contributeFunctions(FunctionContributions functionContributions) {
        functionContributions.getFunctionRegistry()
            .registerPattern("fts_match", "?1 @@ plainto_tsquery('simple', ?2)", 
                functionContributions.getTypeConfiguration().getBasicTypeRegistry().resolve(StandardBasicTypes.BOOLEAN));

        // Cong so ngay vao mot ngay. PostgreSQL va H2 deu hieu DATE + INTEGER.
        functionContributions.getFunctionRegistry()
            .registerPattern("add_days", "(?1 + ?2)",
                functionContributions.getTypeConfiguration().getBasicTypeRegistry().resolve(StandardBasicTypes.LOCAL_DATE));
    }
}

