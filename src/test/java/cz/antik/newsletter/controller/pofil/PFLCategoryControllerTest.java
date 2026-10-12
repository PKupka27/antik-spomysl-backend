package cz.antik.newsletter.controller.pofil;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;
import java.util.Optional;

import cz.antik.newsletter.model.pofil.dto.PFLCategoryDTO;
import cz.antik.newsletter.service.pofil.PFLCategoryService;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class PFLCategoryControllerTest {

    @Mock  PFLCategoryService categoryService;
    @InjectMocks PFLCategoryController controller;

    MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
            .setControllerAdvice(new PFLRestControllerAdvice())
            .build();
    }

    // ─── GET /pofil/categories/{id} ───────────────────────────────────────────

    @Test
    void getById_existing_returns200WithBody() throws Exception {
        PFLCategoryDTO dto = PFLCategoryDTO.builder()
            .id(1)
            .nameCs("Pohlednice")
            .nameEn("Postcards")
            .slug("pohlednice")
            .level(1)
            .itemCount(253_741)
            .children(List.of())
            .build();

        when(categoryService.findById(1)).thenReturn(Optional.of(dto));

        mockMvc.perform(get("/pofil/categories/1"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.id").value(1))
            .andExpect(jsonPath("$.nameCs").value("Pohlednice"))
            .andExpect(jsonPath("$.slug").value("pohlednice"))
            .andExpect(jsonPath("$.itemCount").value(253_741));
    }

    @Test
    void getById_notFound_returns404() throws Exception {
        when(categoryService.findById(999)).thenReturn(Optional.empty());

        mockMvc.perform(get("/pofil/categories/999"))
            .andExpect(status().isNotFound());
    }
}
