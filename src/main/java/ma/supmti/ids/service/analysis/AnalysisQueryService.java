package ma.supmti.ids.service.analysis;

import lombok.RequiredArgsConstructor;
import ma.supmti.ids.dto.AnalysisResponse;
import ma.supmti.ids.mapper.AnalysisMapper;
import ma.supmti.ids.repository.TemperatureAnalysisRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** Read-side queries for the dashboard (kept separate from the write pipeline). */
@Service
@RequiredArgsConstructor
public class AnalysisQueryService {

    private final TemperatureAnalysisRepository analysisRepository;
    private final AnalysisMapper analysisMapper;

    @Transactional(readOnly = true)
    public List<AnalysisResponse> latest(int limit) {
        return analysisMapper.toResponseList(
                analysisRepository.findRecent(PageRequest.of(0, limit)));
    }

    @Transactional(readOnly = true)
    public List<AnalysisResponse> latestForRoom(String roomCode, int limit) {
        return analysisMapper.toResponseList(
                analysisRepository.findRecentByRoomCode(roomCode, PageRequest.of(0, limit)));
    }
}
