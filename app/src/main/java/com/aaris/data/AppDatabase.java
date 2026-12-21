package com.aaris.data;

import android.content.Context;

import androidx.room.AutoMigration;
import androidx.room.Database;
import androidx.room.Room;
import androidx.room.RoomDatabase;

import com.aaris.data.dao.AiDao;
import com.aaris.data.dao.BackupDao;
import com.aaris.data.dao.CropDao;
import com.aaris.data.dao.FarmDao;
import com.aaris.data.dao.LivestockDao;
import com.aaris.data.dao.LogDao;
import com.aaris.data.dao.MapDao;
import com.aaris.data.dao.SceneDao;
import com.aaris.data.dao.OpsDao;
import com.aaris.data.dao.SettingsDao;
import com.aaris.data.dao.SoilDao;
import com.aaris.data.dao.UserDao;
import com.aaris.data.entity.AiModel;
import com.aaris.data.entity.VerticalUnit;
import com.aaris.data.entity.TreeRecord;
import com.aaris.data.entity.TrainingResult;
import com.aaris.data.entity.PoultryFlock;
import com.aaris.data.entity.PondLog;
import com.aaris.data.entity.Pond;
import com.aaris.data.entity.MachineLog;
import com.aaris.data.entity.MapLayer;
import com.aaris.data.entity.ArAnchor;
import com.aaris.data.entity.ArProject;
import com.aaris.data.entity.Model3DAsset;
import com.aaris.data.entity.Machine;
import com.aaris.data.entity.HarvestRecord;
import com.aaris.data.entity.GreenhouseDesign;
import com.aaris.data.entity.FlockEvent;
import com.aaris.data.entity.DroneMission;
import com.aaris.data.entity.AiPrediction;
import com.aaris.data.entity.AnimalEvent;
import com.aaris.data.entity.AppSetting;
import com.aaris.data.entity.AssistantMessage;
import com.aaris.data.entity.AuditLog;
import com.aaris.data.entity.BackupRecord;
import com.aaris.data.entity.CropPlan;
import com.aaris.data.entity.CropSpecies;
import com.aaris.data.entity.Disease;
import com.aaris.data.entity.Farm;
import com.aaris.data.entity.MediaItem;
import com.aaris.data.entity.CommunityNote;
import com.aaris.data.entity.EnvReading;
import com.aaris.data.entity.PriceRecord;
import com.aaris.data.entity.SprayRecord;
import com.aaris.data.entity.FarmTask;
import com.aaris.data.entity.Field;
import com.aaris.data.entity.FieldBoundaryPoint;
import com.aaris.data.entity.IrrigationProject;
import com.aaris.data.entity.LivestockAnimal;
import com.aaris.data.entity.Permission;
import com.aaris.data.entity.PlantObservation;
import com.aaris.data.entity.Role;
import com.aaris.data.entity.RolePermission;
import com.aaris.data.entity.SensorDevice;
import com.aaris.data.entity.SoilSample;
import com.aaris.data.entity.User;
import com.aaris.data.entity.UserRole;

/**
 * aaris_database.db (SRS 7.1). Foreign keys are enforced by Room's generated schema.
 * Schema changes must add a Migration here; exported schemas live in app/schemas.
 */
@Database(version = 6, exportSchema = true,
        autoMigrations = {@AutoMigration(from = 1, to = 2), @AutoMigration(from = 2, to = 3), @AutoMigration(from = 3, to = 4),
                @AutoMigration(from = 4, to = 5),
                @AutoMigration(from = 5, to = 6)},
        entities = {
        User.class, Role.class, Permission.class, UserRole.class, RolePermission.class,
        AppSetting.class, AuditLog.class,
        Farm.class, Field.class, FieldBoundaryPoint.class, CropPlan.class,
        CropSpecies.class, Disease.class, PlantObservation.class,
        LivestockAnimal.class, AnimalEvent.class,
        SoilSample.class, IrrigationProject.class,
        AiModel.class, AiPrediction.class, AssistantMessage.class,
        BackupRecord.class,
        // Version 2: modules M04, M05, M07, M10-M14, M18 (new tables only, migrated automatically).
        GreenhouseDesign.class, VerticalUnit.class, PoultryFlock.class, FlockEvent.class, HarvestRecord.class,
        Pond.class, PondLog.class, TreeRecord.class, Machine.class, MachineLog.class, DroneMission.class,
        TrainingResult.class,
        // Version 3: farm logs (tasks, sprays, prices, climate readings, community notes, media library).
        FarmTask.class, SprayRecord.class, PriceRecord.class, EnvReading.class, CommunityNote.class, MediaItem.class,
        // Version 4: Bluetooth sensors (FR-007).
        SensorDevice.class,
        // Version 5: imported offline maps (FR-008, M20).
        MapLayer.class,
        // Version 6: AR projects, their placed objects and imported 3D models.
        ArProject.class, ArAnchor.class, Model3DAsset.class})
public abstract class AppDatabase extends RoomDatabase {
    public static final String NAME = "aaris_database.db";

    public abstract UserDao users();

    public abstract SettingsDao settings();

    public abstract FarmDao farms();

    public abstract CropDao crops();

    public abstract LivestockDao livestock();

    public abstract SoilDao soil();

    public abstract AiDao ai();

    public abstract BackupDao backups();

    public abstract OpsDao ops();

    public abstract LogDao logs();

    public abstract MapDao maps();

    public abstract SceneDao scenes();

    public static AppDatabase open(Context context) {
        return Room.databaseBuilder(context.getApplicationContext(), AppDatabase.class, NAME)
                .setJournalMode(JournalMode.WRITE_AHEAD_LOGGING)
                .build();
    }
}
