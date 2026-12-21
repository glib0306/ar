package com.aaris.data.dao;

import androidx.room.Dao;
import androidx.room.Delete;
import androidx.room.Insert;
import androidx.room.Query;
import androidx.room.Update;

import com.aaris.data.entity.DroneMission;
import com.aaris.data.entity.FlockEvent;
import com.aaris.data.entity.GreenhouseDesign;
import com.aaris.data.entity.HarvestRecord;
import com.aaris.data.entity.Machine;
import com.aaris.data.entity.MachineLog;
import com.aaris.data.entity.Pond;
import com.aaris.data.entity.PondLog;
import com.aaris.data.entity.PoultryFlock;
import com.aaris.data.entity.TrainingResult;
import com.aaris.data.entity.TreeRecord;
import com.aaris.data.entity.VerticalUnit;

import java.util.List;

/** Records of modules M04, M05, M07, M10, M11, M12, M13, M14 and M18. */
@Dao
public interface OpsDao {
    @Insert
    long insertGreenhouse(GreenhouseDesign x);

    @Update
    void updateGreenhouse(GreenhouseDesign x);

    @Delete
    void deleteGreenhouse(GreenhouseDesign x);

    @Query("SELECT * FROM greenhouse_designs ORDER BY name")
    List<GreenhouseDesign> allGreenhouses();

    @Query("SELECT COUNT(*) FROM greenhouse_designs")
    int countGreenhouses();

    @Insert
    long insertVerticalUnit(VerticalUnit x);

    @Update
    void updateVerticalUnit(VerticalUnit x);

    @Delete
    void deleteVerticalUnit(VerticalUnit x);

    @Query("SELECT * FROM vertical_units ORDER BY name")
    List<VerticalUnit> allVerticalUnits();

    @Query("SELECT COUNT(*) FROM vertical_units")
    int countVerticalUnits();

    @Insert
    long insertFlock(PoultryFlock x);

    @Update
    void updateFlock(PoultryFlock x);

    @Delete
    void deleteFlock(PoultryFlock x);

    @Query("SELECT * FROM poultry_flocks ORDER BY status, name")
    List<PoultryFlock> allFlocks();

    @Query("SELECT COUNT(*) FROM poultry_flocks")
    int countFlocks();

    @Insert
    long insertHarvest(HarvestRecord x);

    @Update
    void updateHarvest(HarvestRecord x);

    @Delete
    void deleteHarvest(HarvestRecord x);

    @Query("SELECT * FROM harvest_records ORDER BY harvestDate DESC, id DESC")
    List<HarvestRecord> allHarvests();

    @Query("SELECT COUNT(*) FROM harvest_records")
    int countHarvests();

    @Insert
    long insertPond(Pond x);

    @Update
    void updatePond(Pond x);

    @Delete
    void deletePond(Pond x);

    @Query("SELECT * FROM ponds ORDER BY name")
    List<Pond> allPonds();

    @Query("SELECT COUNT(*) FROM ponds")
    int countPonds();

    @Insert
    long insertTree(TreeRecord x);

    @Update
    void updateTree(TreeRecord x);

    @Delete
    void deleteTree(TreeRecord x);

    @Query("SELECT * FROM trees ORDER BY tagCode")
    List<TreeRecord> allTrees();

    @Query("SELECT COUNT(*) FROM trees")
    int countTrees();

    @Insert
    long insertMachine(Machine x);

    @Update
    void updateMachine(Machine x);

    @Delete
    void deleteMachine(Machine x);

    @Query("SELECT * FROM machines ORDER BY status, name")
    List<Machine> allMachines();

    @Query("SELECT COUNT(*) FROM machines")
    int countMachines();

    @Insert
    long insertMission(DroneMission x);

    @Update
    void updateMission(DroneMission x);

    @Delete
    void deleteMission(DroneMission x);

    @Query("SELECT * FROM drone_missions ORDER BY status DESC, name")
    List<DroneMission> allMissions();

    @Query("SELECT COUNT(*) FROM drone_missions")
    int countMissions();

    @Insert
    long insertTrainingResult(TrainingResult x);

    @Update
    void updateTrainingResult(TrainingResult x);

    @Delete
    void deleteTrainingResult(TrainingResult x);

    @Query("SELECT * FROM training_results ORDER BY takenAt DESC")
    List<TrainingResult> allTrainingResults();

    @Query("SELECT COUNT(*) FROM training_results")
    int countTrainingResults();

    @Insert
    long insertFlockEvent(FlockEvent x);

    @Update
    void updateFlockEvent(FlockEvent x);

    @Delete
    void deleteFlockEvent(FlockEvent x);

    @Query("SELECT * FROM flock_events WHERE flockId = :parentId ORDER BY eventDate DESC, id DESC")
    List<FlockEvent> flockEvents(long parentId);

    @Insert
    long insertPondLog(PondLog x);

    @Update
    void updatePondLog(PondLog x);

    @Delete
    void deletePondLog(PondLog x);

    @Query("SELECT * FROM pond_logs WHERE pondId = :parentId ORDER BY logDate DESC, id DESC")
    List<PondLog> pondLogs(long parentId);

    @Insert
    long insertMachineLog(MachineLog x);

    @Update
    void updateMachineLog(MachineLog x);

    @Delete
    void deleteMachineLog(MachineLog x);

    @Query("SELECT * FROM machine_logs WHERE machineId = :parentId ORDER BY logDate DESC, id DESC")
    List<MachineLog> machineLogs(long parentId);

    @Query("SELECT * FROM poultry_flocks WHERE id = :id")
    PoultryFlock findFlock(long id);

    @Query("SELECT * FROM ponds WHERE id = :id")
    Pond findPond(long id);

    @Query("SELECT * FROM machines WHERE id = :id")
    Machine findMachine(long id);

    @Query("SELECT COALESCE(SUM(quantityKg), 0) FROM harvest_records")
    double totalHarvestKg();
}
