package ma.supmti.ids.web.rest;

import ma.supmti.ids.domain.entity.Room;
import ma.supmti.ids.domain.entity.SensorReading;
import ma.supmti.ids.exception.GlobalExceptionHandler;
import ma.supmti.ids.service.ingestion.IngestionService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Web-slice test: validation + response contract for the ingestion endpoint. */
@WebMvcTest(ReadingController.class)
@Import(GlobalExceptionHandler.class)
class ReadingControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private IngestionService ingestionService;

    @Test
    void acceptsValidReading() throws Exception {
        Room room = Room.builder().id(1L).code("Room_A").build();
        SensorReading saved = SensorReading.builder().id(42L).room(room).temperature(40).build();
        when(ingestionService.ingest(any())).thenReturn(saved);

        mockMvc.perform(post("/api/v1/readings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"room_id":"Room_A","temperature":40.0,"humidity":55,
                                 "motion":true,"device_health":"OK"}
                                """))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.readingId").value(42))
                .andExpect(jsonPath("$.roomCode").value("Room_A"))
                .andExpect(jsonPath("$.status").value("received"));
    }

    @Test
    void rejectsMissingTemperature() throws Exception {
        mockMvc.perform(post("/api/v1/readings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"room_id":"Room_A","humidity":55}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.violations[0].field").value("temperature"));
    }

    @Test
    void rejectsBlankRoom() throws Exception {
        mockMvc.perform(post("/api/v1/readings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"room_id":"","temperature":30.0}
                                """))
                .andExpect(status().isBadRequest());
    }
}
