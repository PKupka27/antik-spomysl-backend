package cz.antik.newsletter.controller.pofil;

import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;
import java.util.Optional;

import cz.antik.newsletter.model.pofil.dto.PFLCategoryDTO;
import cz.antik.newsletter.model.pofil.dto.PFLProductDTO;
import cz.antik.newsletter.model.pofil.dto.PFLProductPageDTO;
import cz.antik.newsletter.service.pofil.PFLCategoryService;
import cz.antik.newsletter.service.pofil.PFLProductService;

import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.nullValue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Cache-Control na veřejných pofil GETech: anonym → public + s-maxage, admin / přihlášený → no-store. */
@ExtendWith(MockitoExtension.class)
class PFLCacheHeadersTest {

    @Mock PFLCategoryService categoryService;
    @Mock PFLProductService productService;

    MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders
            .standaloneSetup(new PFLCategoryController(categoryService), new PFLProductController(productService))
            .setControllerAdvice(new PFLRestControllerAdvice())
            .build();
    }

    // ─── categories ──────────────────────────────────────────────────────────

    @Test
    void categories_anonymous_publicWithHourOnCdn() throws Exception {
        when(categoryService.findByParentId(1)).thenReturn(List.of());
        mvc.perform(get("/pofil/categories").param("parentId", "1"))
            .andExpect(status().isOk())
            .andExpect(header().string("Cache-Control",
                allOf(containsString("public"), containsString("max-age=300"), containsString("s-maxage=3600"))));
    }

    @Test
    void categories_withAuthorization_noStore() throws Exception {
        when(categoryService.findAll()).thenReturn(List.of());
        mvc.perform(get("/pofil/categories/all").header("Authorization", "Bearer x"))
            .andExpect(status().isOk())
            .andExpect(header().string("Cache-Control", allOf(containsString("no-store"), not(containsString("public")))));
    }

    @Test
    void categories_withAuthCookie_noStore() throws Exception {
        when(categoryService.findAll()).thenReturn(List.of());
        mvc.perform(get("/pofil/categories/all").cookie(new Cookie("pofil_auth", "x")))
            .andExpect(status().isOk())
            .andExpect(header().string("Cache-Control", allOf(containsString("no-store"), not(containsString("public")))));
    }

    @Test
    void categoryById_existing_public() throws Exception {
        when(categoryService.findById(1)).thenReturn(Optional.of(PFLCategoryDTO.builder().id(1).build()));
        mvc.perform(get("/pofil/categories/1"))
            .andExpect(status().isOk())
            .andExpect(header().string("Cache-Control", containsString("s-maxage=3600")));
    }

    @Test
    void categoryById_notFound_notCached() throws Exception {
        when(categoryService.findById(999)).thenReturn(Optional.empty());
        mvc.perform(get("/pofil/categories/999"))
            .andExpect(status().isNotFound())
            .andExpect(header().string("Cache-Control", nullValue()));
    }

    // ─── products ────────────────────────────────────────────────────────────

    @Test
    void productList_anonymous_publicFiveMinutesOnCdn() throws Exception {
        when(productService.search(any())).thenReturn(new PFLProductPageDTO());
        mvc.perform(get("/pofil/products").param("categoryId", "1"))
            .andExpect(status().isOk())
            .andExpect(header().string("Cache-Control",
                allOf(containsString("public"), containsString("max-age=60"), containsString("s-maxage=300"))));
    }

    @Test
    void productList_withAuthorization_noStore() throws Exception {
        when(productService.search(any())).thenReturn(new PFLProductPageDTO());
        mvc.perform(get("/pofil/products").header("Authorization", "Bearer x"))
            .andExpect(status().isOk())
            .andExpect(header().string("Cache-Control", allOf(containsString("no-store"), not(containsString("public")))));
    }

    @Test
    void productList_withAuthCookie_noStore() throws Exception {
        when(productService.search(any())).thenReturn(new PFLProductPageDTO());
        mvc.perform(get("/pofil/products").cookie(new Cookie("pofil_auth", "x")))
            .andExpect(status().isOk())
            .andExpect(header().string("Cache-Control", allOf(containsString("no-store"), not(containsString("public")))));
    }

    @Test
    void productDetail_anonymous_onlyCdnMinute() throws Exception {
        when(productService.findByPofilId(42)).thenReturn(Optional.of(new PFLProductDTO()));
        mvc.perform(get("/pofil/products/42"))
            .andExpect(status().isOk())
            .andExpect(header().string("Cache-Control",
                allOf(containsString("public"), containsString("max-age=0"), containsString("s-maxage=60"))));
    }

    @Test
    void productDetail_notFound_notPublic() throws Exception {
        when(productService.findByPofilId(999999999)).thenReturn(Optional.empty());
        mvc.perform(get("/pofil/products/999999999"))
            .andExpect(status().isNotFound())
            .andExpect(header().string("Cache-Control", nullValue()));
    }
}
