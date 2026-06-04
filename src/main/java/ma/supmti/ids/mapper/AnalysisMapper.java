package ma.supmti.ids.mapper;

import ma.supmti.ids.domain.entity.TemperatureAnalysis;
import ma.supmti.ids.dto.AnalysisResponse;
import org.mapstruct.Mapping;
import org.mapstruct.Mapper;

import java.util.List;

/** Maps {@link TemperatureAnalysis} entities to API responses (entities never leak out). */
@Mapper(componentModel = "spring")
public interface AnalysisMapper {

    @Mapping(target = "roomCode", source = "room.code")
    @Mapping(target = "roomName", source = "room.name")
    AnalysisResponse toResponse(TemperatureAnalysis analysis);

    List<AnalysisResponse> toResponseList(List<TemperatureAnalysis> analyses);
}
