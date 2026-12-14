package com.boxhilltravel.customer.service;

import com.boxhilltravel.core.domain.bo.CustomerContactUsBo;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.json.JsonMapper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;

@Tag("dev")
@Tag("prod")
@Tag("local")
class ContactUsBoJsonTest {

    // Same setting as spring.jackson.deserialization.fail_on_unknown_properties=false in application.yml
    private final JsonMapper mapper = JsonMapper.builder()
        .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
        .build();

    @Test
    void trapFieldsAreReadAndNeverWrittenBack() {
        CustomerContactUsBo bo = mapper.readValue(
            "{\"fullName\":\"Jane\",\"message\":\"Hi\",\"website\":\"x\",\"formStartedAt\":1765000000000,\"somethingNew\":1}",
            CustomerContactUsBo.class);
        assertEquals("x", bo.getWebsite());
        assertEquals(1765000000000L, bo.getFormStartedAt());

        String json = mapper.writeValueAsString(bo);
        assertFalse(json.contains("formStartedAt"));
        assertFalse(json.contains("\"website\""));
    }

    @Test
    void olderPayloadWithoutTrapFieldsStillParses() {
        CustomerContactUsBo bo = mapper.readValue("{\"fullName\":\"Jane\",\"message\":\"Hi\"}", CustomerContactUsBo.class);
        assertNull(bo.getWebsite());
        assertNull(bo.getFormStartedAt());
    }
}
