package br.edu.scanner.data.local.db;

import android.content.Context;

import androidx.room.Database;
import androidx.room.Room;
import androidx.room.RoomDatabase;
import androidx.room.TypeConverters;

import br.edu.scanner.data.local.dao.RecentProductDao;
import br.edu.scanner.data.local.entity.RecentProductEntity;

/**
 * Banco de dados Room central da aplicação NutriScan.
 */
@Database(entities = {RecentProductEntity.class}, version = 1, exportSchema = false)
@TypeConverters({Converters.class})
public abstract class AppDatabase extends RoomDatabase {

    private static final String DATABASE_NAME = "nutriscan_database";
    private static volatile AppDatabase sInstance;

    public abstract RecentProductDao recentProductDao();

    public static AppDatabase getInstance(Context context) {
        if (sInstance == null) {
            synchronized (AppDatabase.class) {
                if (sInstance == null) {
                    sInstance = Room.databaseBuilder(
                            context.getApplicationContext(),
                            AppDatabase.class,
                            DATABASE_NAME
                    ).fallbackToDestructiveMigration().build();
                }
            }
        }
        return sInstance;
    }
}

