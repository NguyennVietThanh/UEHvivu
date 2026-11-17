package db.migration.sqlserver;
import org.flywaydb.core.api.migration.*;
public class V20__complete_bus_and_room_catalog extends BaseJavaMigration {
  @Override public void migrate(Context context) throws Exception { db.migration.CompleteCatalog.seed(context.getConnection()); }
}
