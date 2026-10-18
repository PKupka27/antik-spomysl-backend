package cz.antik.newsletter.controller.pofil;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import cz.antik.newsletter.model.pofil.dao.PFLProductDAO;

@ExtendWith(MockitoExtension.class)
class PFLProductIdsControllerTest {

    @Mock MongoTemplate mongoTemplate;
    @InjectMocks PFLProductIdsController controller;
    MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(controller).setControllerAdvice(new PFLRestControllerAdvice()).build();
    }

    @Test
    void ids_returnsProjection() throws Exception {
        PFLProductDAO p = new PFLProductDAO();
        p.setPofilId(260849);
        p.setInsertedAt(1700000000L);
        when(mongoTemplate.find(any(Query.class), eq(PFLProductDAO.class))).thenReturn(List.of(p));
        mvc.perform(get("/pofil/products/ids").param("fromId", "225000").param("toId", "270000"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.items[0].pofilId").value(260849))
            .andExpect(jsonPath("$.total").value(1));
    }

    @Test
    void idsByPath_returnsProjection_andIsCacheable() throws Exception {
        PFLProductDAO p = new PFLProductDAO();
        p.setPofilId(230001);
        when(mongoTemplate.find(any(Query.class), eq(PFLProductDAO.class))).thenReturn(List.of(p));
        mvc.perform(get("/pofil/products/ids/range/225000"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.fromId").value(225000))
            .andExpect(jsonPath("$.toId").value(270000))
            .andExpect(jsonPath("$.items[0].pofilId").value(230001))
            .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.header().string("Cache-Control", "max-age=3600"));
    }

    @Test
    void idsQueryVariant_isNotCacheable() throws Exception {
        when(mongoTemplate.find(any(Query.class), eq(PFLProductDAO.class))).thenReturn(List.of());
        mvc.perform(get("/pofil/products/ids").param("fromId", "0"))
            .andExpect(status().isOk())
            .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.header().string("Cache-Control", "no-store"));
    }

    @Test
    void ids_rangeTooLarge_returns400() throws Exception {
        mvc.perform(get("/pofil/products/ids").param("fromId", "0").param("toId", "100000"))
            .andExpect(status().isBadRequest());
    }

    @Test
    void ids_negativeFrom_returns400() throws Exception {
        mvc.perform(get("/pofil/products/ids").param("fromId", "-1"))
            .andExpect(status().isBadRequest());
    }

    @Test
    void stats_returnsTotalAndMax() throws Exception {
        PFLProductDAO p = new PFLProductDAO();
        p.setPofilId(304056);
        when(mongoTemplate.count(any(Query.class), eq(PFLProductDAO.class))).thenReturn(253000L);
        when(mongoTemplate.findOne(any(Query.class), eq(PFLProductDAO.class))).thenReturn(p);
        mvc.perform(get("/pofil/products/ids/stats"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.total").value(253000))
            .andExpect(jsonPath("$.maxPofilId").value(304056))
            .andExpect(jsonPath("$.rangeSize").value(45000));
    }
}
