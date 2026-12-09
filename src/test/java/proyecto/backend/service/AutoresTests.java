package proyecto.backend.service;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Map;

import org.junit.jupiter.api.Test;

import tools.jackson.databind.json.JsonMapper;

/** Lectura de las respuestas de las APIs de autores. No se conecta a internet. */
class AutoresTests {

    private final JsonMapper json = JsonMapper.builder().build();

    @Test
    void seLeenLosAutoresDeOpenLibrary() {
        Map<String, String> autores = AutoresService.autoresOpenLibrary(json, """
                {"ISBN:9788478690282": {"title": "0 a 3 años",
                    "authors": [{"name": "Juan Díaz Curiel"}, {"name": "Margarita Vidal Lucena"}]},
                 "ISBN:9788427203204": {"authors": []}}""");
        assertEquals(Map.of("9788478690282", "Juan Díaz Curiel, Margarita Vidal Lucena"), autores);
    }

    @Test
    void seLeenLosAutoresDeGoogleBooks() {
        assertEquals("Jeff Kinney", AutoresService.autoresGoogle(json,
                "{\"items\": [{\"volumeInfo\": {\"authors\": [\"Jeff Kinney\", \"Jeff Kinney\"]}}]}"));
        assertEquals("", AutoresService.autoresGoogle(json, "{}"));
        assertEquals("Ana, Luis y otros", AutoresService.autoresGoogle(json,
                "{\"items\": [{\"volumeInfo\": {\"authors\": [\"Ana\", \"Luis\", \"Eva\"]}}]}"));
    }
}
