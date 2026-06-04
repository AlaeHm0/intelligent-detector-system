package ma.supmti.ids.web.rest;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import ma.supmti.ids.dto.AnalysisResponse;
import ma.supmti.ids.dto.RoomHeatDto;
import ma.supmti.ids.service.analysis.AnalysisQueryService;
import ma.supmti.ids.service.room.RoomService;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Read endpoints backing the dashboard (initial snapshot + history). */
@Tag(name = "Dashboard", description = "Heat-map snapshot and analysis history")
@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
@Validated
public class DashboardApiController {

    private final RoomService roomService;
    private final AnalysisQueryService analysisQueryService;

    @Operation(summary = "Heat-map snapshot",
            description = "Every known room with its latest analysis (for initial dashboard load).")
    @GetMapping("/dashboard/rooms")
    public List<RoomHeatDto> rooms() {
        return roomService.heatSnapshot();
    }

    @Operation(summary = "Latest analyses across all rooms")
    @GetMapping("/analyses/latest")
    public List<AnalysisResponse> latest(
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int limit) {
        return analysisQueryService.latest(limit);
    }

    @Operation(summary = "Recent analyses for a single room (trend)")
    @GetMapping("/rooms/{code}/analyses")
    public List<AnalysisResponse> roomAnalyses(
            @PathVariable String code,
            @RequestParam(defaultValue = "30") @Min(1) @Max(200) int limit) {
        return analysisQueryService.latestForRoom(code, limit);
    }
}
