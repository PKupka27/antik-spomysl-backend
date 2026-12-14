package cz.antik.newsletter.service.antik;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mapstruct.factory.Mappers;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;

import cz.antik.newsletter.exception.ApiException;
import cz.antik.newsletter.model.mappers.ProductMapper;
import cz.antik.newsletter.model.mappers.SoldProductMapper;
import cz.antik.newsletter.model.payload.request.ProductFilterRequest;
import cz.antik.newsletter.repository.CurrencyRatesRepository;
import cz.antik.newsletter.repository.ProductRepository;
import cz.antik.newsletter.repository.SoldProductRepository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Viditelnost v search(): fromAdmin:true bez role ADMIN vrací 401/403 (spustí refresh tokenu
 * v administraci) místo tiché degradace na anonymní výsledky. Anonym ani ne-admin nikdy
 * nedostanou fromAdmin=true do repository.
 */
@ExtendWith(MockitoExtension.class)
class ProductServiceImplSearchTest {

    private static final Pageable PAGE = PageRequest.of(0, 20);
    private static final Sort SORT = Sort.by("publicated");

    @Mock ProductRepository productRepository;
    @Mock CurrencyRatesRepository currencyRatesRepository;
    @Mock SoldProductRepository soldProductRepository;
    @Spy ProductMapper productMapper = Mappers.getMapper(ProductMapper.class);
    @Spy SoldProductMapper soldProductMapper = Mappers.getMapper(SoldProductMapper.class);

    @InjectMocks ProductServiceImpl service;

    @AfterEach
    void clearSecurity() {
        SecurityContextHolder.clearContext();
    }

    private static void authenticate(String role) {
        SecurityContextHolder.getContext().setAuthentication(
            new UsernamePasswordAuthenticationToken("user", null, List.of(new SimpleGrantedAuthority(role))));
    }

    private static ProductFilterRequest filter(boolean fromAdmin) {
        ProductFilterRequest f = new ProductFilterRequest();
        f.setFromAdmin(fromAdmin);
        return f;
    }

    private void stubSearch() {
        when(productRepository.search(any(), any(), any())).thenReturn(new PageImpl<>(List.of()));
    }

    private ProductFilterRequest capturedFilter() {
        ArgumentCaptor<ProductFilterRequest> captor = ArgumentCaptor.forClass(ProductFilterRequest.class);
        verify(productRepository).search(captor.capture(), any(), any());
        return captor.getValue();
    }

    @Test
    void anonymousWithFromAdmin_returns401() {
        assertThatThrownBy(() -> service.search(filter(true), PAGE, SORT))
            .isInstanceOfSatisfying(ApiException.class,
                e -> assertThat(e.getStatus()).isEqualTo(HttpStatus.UNAUTHORIZED));
        verify(productRepository, never()).search(any(), any(), any());
    }

    @Test
    void loggedInNonAdminWithFromAdmin_returns403() {
        authenticate("ROLE_RENTAL");
        assertThatThrownBy(() -> service.search(filter(true), PAGE, SORT))
            .isInstanceOfSatisfying(ApiException.class,
                e -> assertThat(e.getStatus()).isEqualTo(HttpStatus.FORBIDDEN));
        verify(productRepository, never()).search(any(), any(), any());
    }

    @Test
    void adminWithFromAdmin_passesFromAdminTrue() {
        authenticate("ROLE_ADMIN");
        stubSearch();
        service.search(filter(true), PAGE, SORT);
        ProductFilterRequest f = capturedFilter();
        assertThat(f.isFromAdmin()).isTrue();
        assertThat(f.isLoggedIn()).isTrue();
    }

    @Test
    void adminWithoutFromAdmin_passesFromAdminFalse() {
        authenticate("ROLE_ADMIN");
        stubSearch();
        service.search(filter(false), PAGE, SORT);
        ProductFilterRequest f = capturedFilter();
        assertThat(f.isFromAdmin()).isFalse();
        assertThat(f.isLoggedIn()).isTrue();
    }

    @Test
    void anonymousWithoutFromAdmin_publicWebUnchanged() {
        stubSearch();
        service.search(filter(false), PAGE, SORT);
        ProductFilterRequest f = capturedFilter();
        assertThat(f.isFromAdmin()).isFalse();
        assertThat(f.isLoggedIn()).isFalse();
    }

    @Test
    void newestProductsAsAnonymous_noExceptionAndFromAdminFalse() {
        stubSearch();
        assertThat(service.getNewestProducts()).isEmpty();
        ProductFilterRequest f = capturedFilter();
        assertThat(f.isFromAdmin()).isFalse();
        assertThat(f.isLoggedIn()).isFalse();
    }
}
