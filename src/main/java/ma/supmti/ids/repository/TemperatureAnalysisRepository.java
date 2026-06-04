package ma.supmti.ids.repository;

import ma.supmti.ids.domain.entity.TemperatureAnalysis;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface TemperatureAnalysisRepository extends JpaRepository<TemperatureAnalysis, Long> {

    /** Most-recent analyses across all rooms, newest first (for the reports table). */
    @Query("""
            select a from TemperatureAnalysis a
            join fetch a.room
            order by a.createdAt desc
            """)
    List<TemperatureAnalysis> findRecent(Pageable pageable);

    /**
     * The single latest analysis for each room — the current state of the heat-map.
     * Compares against the per-room max(createdAt).
     */
    @Query("""
            select a from TemperatureAnalysis a
            join fetch a.room r
            where a.createdAt = (
                select max(a2.createdAt) from TemperatureAnalysis a2 where a2.room = r
            )
            order by r.code
            """)
    List<TemperatureAnalysis> findLatestPerRoom();

    /** Recent analyses for one room (for the per-room trend chart), newest first. */
    @Query("""
            select a from TemperatureAnalysis a
            join fetch a.room r
            where r.code = :code
            order by a.createdAt desc
            """)
    List<TemperatureAnalysis> findRecentByRoomCode(@Param("code") String code, Pageable pageable);
}
