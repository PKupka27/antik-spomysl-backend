package cz.antik.newsletter.controller.pofil;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import cz.antik.newsletter.model.pofil.dto.PFLAdminCategoryDTO;
import cz.antik.newsletter.model.pofil.dto.PFLAdminCategoryListDTO;
import cz.antik.newsletter.model.pofil.dto.PFLAdminCategoryRecountResult;
import cz.antik.newsletter.model.pofil.dto.PFLAdminCategoryUpdateResult;
import cz.antik.newsletter.service.pofil.PFLAdminCategoryService;
import cz.antik.newsletter.service.pofil.PFLCategoryConflictException;
import cz.antik.newsletter.service.pofil.PFLNotFoundException;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class PFLAdminCategoryControllerTest {

    @Mock PFLAdminCategoryService service;
    @InjectMocks PFLAdminCategoryController controller;

    MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
            .setControllerAdvice(new PFLRestControllerAdvice())
            .build();
    }

    @Test
    void list_hasNoStore() throws Exception {
        when(service.list()).thenReturn(PFLAdminCategoryListDTO.builder()
            .items(List.of(PFLAdminCategoryDTO.builder().id(1).nameCs("POHLEDNICE").childCount(3).build())).total(1).build());

        mockMvc.perform(get("/pofil/admin/categories"))
            .andExpect(status().isOk())
            .andExpect(header().string("Cache-Control", "no-store"))
            .andExpect(jsonPath("$.total").value(1))
            .andExpect(jsonPath("$.items[0].childCount").value(3));
    }

    @Test
    void detail_notFound_404() throws Exception {
        when(service.get(9)).thenThrow(new PFLNotFoundException("Category not found: 9"));

        mockMvc.perform(get("/pofil/admin/categories/9"))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.error").value("Category not found: 9"));
    }

    @Test
    void create_201WithLocation() throws Exception {
        when(service.create(any())).thenReturn(PFLAdminCategoryDTO.builder().id(6082).nameCs("Nová").build());

        mockMvc.perform(post("/pofil/admin/categories")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"nameCs\":\"Nová\",\"parentId\":510}"))
            .andExpect(status().isCreated())
            .andExpect(header().string("Location", "/pofil/admin/categories/6082"))
            .andExpect(header().string("Cache-Control", "no-store"))
            .andExpect(jsonPath("$.id").value(6082));
    }

    @Test
    void create_blankName_400Validation() throws Exception {
        mockMvc.perform(post("/pofil/admin/categories")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"nameCs\":\" \"}"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.error").value("VALIDATION"))
            .andExpect(jsonPath("$.fields.nameCs").exists());
        verifyNoInteractions(service);
    }

    @Test
    void update_invalidSlug_400Validation_butEmptySlugAllowed() throws Exception {
        mockMvc.perform(patch("/pofil/admin/categories/3")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"slug\":\"Neplatný\"}"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.fields.slug").exists());

        when(service.update(eq(3), any(), eq(false))).thenReturn(PFLAdminCategoryUpdateResult.builder()
            .category(PFLAdminCategoryDTO.builder().id(3).build()).build());
        mockMvc.perform(patch("/pofil/admin/categories/3")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"slug\":\"\",\"nameCs\":\"X\"}"))
            .andExpect(status().isOk());
    }

    @Test
    void update_dryRunFlagPropagated() throws Exception {
        when(service.update(eq(3), any(), eq(true))).thenReturn(PFLAdminCategoryUpdateResult.builder()
            .category(PFLAdminCategoryDTO.builder().id(3).build()).moved(false).build());

        mockMvc.perform(patch("/pofil/admin/categories/3").param("dryRun", "true")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"parentId\":5}"))
            .andExpect(status().isOk())
            .andExpect(header().string("Cache-Control", "no-store"))
            .andExpect(jsonPath("$.moved").value(false));
        verify(service).update(eq(3), any(), eq(true));
    }

    @Test
    void delete_204() throws Exception {
        mockMvc.perform(delete("/pofil/admin/categories/7"))
            .andExpect(status().isNoContent())
            .andExpect(header().string("Cache-Control", "no-store"));
        verify(service).delete(7);
    }

    @Test
    void delete_inUse_409Shape() throws Exception {
        Map<String, Object> extra = new LinkedHashMap<>();
        extra.put("childCount", 2L);
        extra.put("productCount", 0L);
        extra.put("archivedProductCount", 0L);
        doThrow(new PFLCategoryConflictException("CATEGORY_IN_USE", "Kategorie obsahuje 2 podkategorií.", extra))
            .when(service).delete(7);

        mockMvc.perform(delete("/pofil/admin/categories/7"))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.error").value("CATEGORY_IN_USE"))
            .andExpect(jsonPath("$.detail").value("Kategorie obsahuje 2 podkategorií."))
            .andExpect(jsonPath("$.childCount").value(2))
            .andExpect(jsonPath("$.productCount").value(0))
            .andExpect(jsonPath("$.archivedProductCount").value(0))
            .andExpect(jsonPath("$.message").doesNotExist());
    }

    @Test
    void recount_withoutBody_isPreview() throws Exception {
        when(service.recount(eq(5), isNull())).thenReturn(PFLAdminCategoryRecountResult.builder()
            .applied(false).items(List.of()).build());

        mockMvc.perform(post("/pofil/admin/categories/5/recount"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.applied").value(false));
    }
}
