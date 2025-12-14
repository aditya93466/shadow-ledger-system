package com.shadowledger.event.controller;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(EventController.class)
public class EventControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private KafkaTemplate<String, Object> kafka;

    @Test
    public void testCreateEvent_Success() throws Exception {
        String json = "{\"eventId\":\"E7001\",\"accountId\":\"A10\",\"type\":\"credit\",\"amount\":1000,\"timestamp\":1735561800000}";

        mockMvc.perform(post("/events")
                .contentType(MediaType.APPLICATION_JSON)
                .content(json))
                .andExpect(status().isAccepted());

        verify(kafka).send(eq("transactions.raw"), eq("A10"), any());
    }

    @Test
    public void testCreateEvent_MissingEventId() throws Exception {
        String json = "{\"accountId\":\"A10\",\"type\":\"credit\",\"amount\":1000,\"timestamp\":1735561800000}";
        mockMvc.perform(post("/events").contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isBadRequest());
    }

    @Test
    public void testCreateEvent_DuplicateEventId() throws Exception {
        String json = "{\"eventId\":\"E7002\",\"accountId\":\"A10\",\"type\":\"credit\",\"amount\":1000,\"timestamp\":1735561800000}";

        // First One
        mockMvc.perform(post("/events").contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isAccepted());

        // Duplicate
        mockMvc.perform(post("/events").contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isConflict());
    }

    @Test
    public void testCreateEvent_InvalidAmount() throws Exception {
        String json = "{\"eventId\":\"E7003\",\"accountId\":\"A10\",\"type\":\"credit\",\"amount\":-10,\"timestamp\":1735561800000}";
        mockMvc.perform(post("/events").contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isBadRequest());
    }

    @Test
    public void testCreateEvent_InvalidType() throws Exception {
        String json = "{\"eventId\":\"E7004\",\"accountId\":\"A10\",\"type\":\"INVALID\",\"amount\":1000,\"timestamp\":1735561800000}";
        mockMvc.perform(post("/events").contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isBadRequest());
    }

    @Test
    public void testCreateEvent_MissingTimestamp() throws Exception {
        String json = "{\"eventId\":\"E7005\",\"accountId\":\"A10\",\"type\":\"credit\",\"amount\":1000}";
        mockMvc.perform(post("/events").contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isBadRequest());
    }
}
