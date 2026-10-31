package db.migration.sqlserver;

import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;

/** Seeds the domestic catalog; the data lives in {@link db.migration.DomesticTours}. */
public class V8__Domestic_tours extends BaseJavaMigration {
  @Override
  public void migrate(Context context) throws Exception {
    db.migration.DomesticTours.seed(context.getConnection());
  }
}
