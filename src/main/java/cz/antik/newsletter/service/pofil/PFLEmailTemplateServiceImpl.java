package cz.antik.newsletter.service.pofil;

import jakarta.annotation.PostConstruct;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

import cz.antik.newsletter.model.pofil.dao.PFLEmailTemplateDAO;
import cz.antik.newsletter.model.pofil.dto.PFLEmailTemplateDTO;
import cz.antik.newsletter.repository.pofil.PFLEmailTemplateRepository;
import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class PFLEmailTemplateServiceImpl implements PFLEmailTemplateService {

    private final PFLEmailTemplateRepository repository;

    @PostConstruct
    public void initTemplates() {
        if (repository.count() > 0) return;
        long now = Instant.now().getEpochSecond();

        List<PFLEmailTemplateDAO> templates = List.of(

            // ── DEFAULT (výchozí – auto-triggered) ───────────────────────────

            PFLEmailTemplateDAO.builder()
                .key("default_cod")
                .label("Potvrzení – dobírka")
                .subject("Potvrzení přijetí objednávky – pofil.cz")
                .body("Vážený zákazníku,\n"
                    + "děkujeme Vám za Vaší objednávku.<br>Vaše objednávka byla přijata.<br>\n"
                    + "Po odeslání zboží na dobírku budete informováni e-mailem.<br>\n"
                    + "<br>\n"
                    + "pofil.cz")
                .variables(List.of())
                .type("DEFAULT").active(true).createdAt(now).updatedAt(now).build(),

            PFLEmailTemplateDAO.builder()
                .key("default_personal_pickup")
                .label("Potvrzení – osobní odběr")
                .subject("Potvrzení přijetí objednávky – pofil.cz")
                .body("Vážený zákazníku,\n"
                    + "děkujeme Vám za Vaší objednávku.<br>Vaše objednávka byla přijata.<br>\n"
                    + "O připraveném zboží k osobnímu odběru budete informováni e-mailem.<br>\n"
                    + "<br>\n"
                    + "pofil.cz")
                .variables(List.of())
                .type("DEFAULT").active(true).createdAt(now).updatedAt(now).build(),

            PFLEmailTemplateDAO.builder()
                .key("default_unknown_shipping")
                .label("Potvrzení – neznámá cena poštovného")
                .subject("Potvrzení přijetí objednávky – pofil.cz")
                .body("Vážený zákazníku,\n"
                    + "děkujeme Vám za Vaší objednávku.<br>Vaše objednávka byla přijata.<br>\n"
                    + "V nejbližší době budete kontaktováni naším zaměstnancem, který Vám sděli cenu poštovného.<br>\n"
                    + "<br>\n"
                    + "pofil.cz")
                .variables(List.of())
                .type("DEFAULT").active(true).createdAt(now).updatedAt(now).build(),

            PFLEmailTemplateDAO.builder()
                .key("default_bank_transfer_fio")
                .label("Potvrzení – bankovní převod (FIO)")
                .subject("Potvrzení přijetí objednávky – platba převodem – pofil.cz")
                .body("Vážený zákazníku,\n"
                    + "děkujeme Vám za Vaší objednávku.<br>Vaše objednávka byla přijata.<br>\n"
                    + "<br>\n"
                    + "Platbu uhraďte ve prospěch účtu: <b>2800144036/2010 Fio bank, Kladno</b><br>\n"
                    + "Částka: <b>##CASTKA##</b><br>\n"
                    + "Variabilní symbol: <b>##VARSYMBOL##</b><br>\n"
                    + "Nejpozději do: <b>##DATUMSPLATNOSTI##</b><br>\n"
                    + "<br>\n"
                    + "pofil.cz")
                .variables(List.of("##CASTKA##", "##VARSYMBOL##", "##DATUMSPLATNOSTI##"))
                .type("DEFAULT").active(true).createdAt(now).updatedAt(now).build(),

            PFLEmailTemplateDAO.builder()
                .key("default_paypal_domestic")
                .label("Potvrzení – PayPal (tuzemsko)")
                .subject("Potvrzení přijetí objednávky – PayPal – pofil.cz")
                .body("Vážený zákazníku,\n"
                    + "děkujeme Vám za Vaší objednávku.<br>Vaše objednávka byla přijata.<br>\n"
                    + "<br>\n"
                    + "Jestliže jste nevyužil automatickou platbu z našich stránek, "
                    + "platbu uhraďte ve prospěch účtu PayPal: <b>shop@postcards-filokartie.com</b> "
                    + "název účtu – Nabytek Spomysl s.r.o.<br>\n"
                    + "Částka: <b>##CASTKA##</b><br>\n"
                    + "Variabilní symbol: <b>##VARSYMBOL##</b><br>\n"
                    + "Nejpozději do: <b>##DATUMSPLATNOSTI##</b><br>\n"
                    + "<br>\n"
                    + "pofil.cz")
                .variables(List.of("##CASTKA##", "##VARSYMBOL##", "##DATUMSPLATNOSTI##"))
                .type("DEFAULT").active(true).createdAt(now).updatedAt(now).build(),

            PFLEmailTemplateDAO.builder()
                .key("default_paypal_eu")
                .label("Potvrzení – PayPal (EU)")
                .subject("Potvrzení přijetí objednávky – PayPal – pofil.cz")
                .body("Vážený zákazníku,\n"
                    + "děkujeme Vám za Vaší objednávku.<br>Vaše objednávka byla přijata.<br>\n"
                    + "<br>\n"
                    + "Jestliže jste nevyužil automatickou platbu z našich stránek, platbu "
                    + "uhraďte ve prospěch účtu PayPal: <b>shop@postcards-filokartie.com</b> "
                    + "název účtu – Nabytek Spomysl s.r.o.<br>\n"
                    + "Částka: <b>##CASTKA##</b><br>\n"
                    + "Variabilní symbol: <b>##VARSYMBOL##</b><br>\n"
                    + "Nejpozději do: <b>##DATUMSPLATNOSTI##</b><br>\n"
                    + "<br>\n"
                    + "pofil.cz")
                .variables(List.of("##CASTKA##", "##VARSYMBOL##", "##DATUMSPLATNOSTI##"))
                .type("DEFAULT").active(true).createdAt(now).updatedAt(now).build(),

            PFLEmailTemplateDAO.builder()
                .key("default_paypal_world")
                .label("Potvrzení – PayPal (svět)")
                .subject("Potvrzení přijetí objednávky – PayPal – pofil.cz")
                .body("Vážený zákazníku,\n"
                    + "děkujeme Vám za Vaší objednávku.<br>Vaše objednávka byla přijata.<br>\n"
                    + "<br>\n"
                    + "Jestliže jste nevyužil automatickou platbu z našich stránek, platbu "
                    + "uhraďte ve prospěch účtu PayPal: <b>shop@postcards-filokartie.com</b> "
                    + "název účtu – Nabytek Spomysl s.r.o.<br>\n"
                    + "Částka: <b>##CASTKA##</b><br>\n"
                    + "Variabilní symbol: <b>##VARSYMBOL##</b><br>\n"
                    + "Nejpozději do: <b>##DATUMSPLATNOSTI##</b><br>\n"
                    + "<br>\n"
                    + "pofil.cz")
                .variables(List.of("##CASTKA##", "##VARSYMBOL##", "##DATUMSPLATNOSTI##"))
                .type("DEFAULT").active(true).createdAt(now).updatedAt(now).build(),

            PFLEmailTemplateDAO.builder()
                .key("default_cash_mail_eu")
                .label("Potvrzení – hotovost poštou (EU)")
                .subject("Potvrzení přijetí objednávky – platba poštou – pofil.cz")
                .body("Vážený zákazníku,\n"
                    + "děkujeme Vám za Vaší objednávku.<br>Vaše objednávka byla přijata.<br>\n"
                    + "<br>\n"
                    + "Částku <b>##CASTKA##</b> zašlete cenným psaním na adresu naší společnosti "
                    + "a jako variabilní symbol uveďte <b>##VARSYMBOL##</b>.<br>\n"
                    + "<br>\n"
                    + "Adresa společnosti:<br>\n"
                    + "<br>\n"
                    + "Nábytek Spomyšl s.r.o.<br>\n"
                    + "Spomyšl čp.146<br>\n"
                    + "277 05 – Spomyšl<br>\n"
                    + "Czech Republic<br>\n"
                    + "<br>\n"
                    + "pofil.cz")
                .variables(List.of("##CASTKA##", "##VARSYMBOL##"))
                .type("DEFAULT").active(true).createdAt(now).updatedAt(now).build(),

            PFLEmailTemplateDAO.builder()
                .key("default_cash_mail_world")
                .label("Potvrzení – hotovost poštou (svět)")
                .subject("Potvrzení přijetí objednávky – platba poštou – pofil.cz")
                .body("Vážený zákazníku,\n"
                    + "děkujeme Vám za Vaší objednávku.<br>Vaše objednávka byla přijata.<br>\n"
                    + "<br>\n"
                    + "Částku <b>##CASTKA##</b> zašlete cenným psaním na adresu naší společnosti "
                    + "a jako variabilní symbol uveďte <b>##VARSYMBOL##</b>.<br>\n"
                    + "<br>\n"
                    + "Adresa společnosti:<br>\n"
                    + "<br>\n"
                    + "Nábytek Spomyšl s.r.o.<br>\n"
                    + "Spomyšl čp.146<br>\n"
                    + "277 05 – Spomyšl<br>\n"
                    + "Czech Republic<br>\n"
                    + "<br>\n"
                    + "pofil.cz")
                .variables(List.of("##CASTKA##", "##VARSYMBOL##"))
                .type("DEFAULT").active(true).createdAt(now).updatedAt(now).build(),

            PFLEmailTemplateDAO.builder()
                .key("default_iban")
                .label("IBAN informace")
                .subject("Platební údaje – IBAN – pofil.cz")
                .body("IBAN:\n"
                    + "CZ9520100000002800144036\n"
                    + "BIC/SWIFT:\n"
                    + "FIOBCZPPXXX")
                .variables(List.of())
                .type("DEFAULT").active(true).createdAt(now).updatedAt(now).build(),

            // ── MANUAL (ostatní – ručně odesílané) ──────────────────────────

            PFLEmailTemplateDAO.builder()
                .key("manual_shipped_cp")
                .label("Zásilka odeslána – Česká pošta")
                .subject("Vaše objednávka ##VARSYMBOL## byla odeslána – pofil.cz")
                .body("Vaše objednávka <b>##VARSYMBOL##</b> byla dnes odeslána.<br>\n"
                    + "Očekávejte ji v nejbližší době.<br>\n"
                    + "Identifikační kód balíku: <b>##KODBALIKU##</b>\n"
                    + "<br><br>\n"
                    + "pofil.cz")
                .variables(List.of("##VARSYMBOL##", "##KODBALIKU##"))
                .type("MANUAL").active(true).createdAt(now).updatedAt(now).build(),

            PFLEmailTemplateDAO.builder()
                .key("manual_shipped_cod")
                .label("Zásilka odeslána – dobírka")
                .subject("Vaše objednávka ##VARSYMBOL## byla odeslána – pofil.cz")
                .body("Vaše objednávka ##VARSYMBOL## byla odeslána.\n"
                    + "Očekávejte ji v nejbližší době.\n"
                    + "Identifikační kód balíku: ##KODBALIKU##\n\n"
                    + "pofil.cz")
                .variables(List.of("##VARSYMBOL##", "##KODBALIKU##"))
                .type("MANUAL").active(true).createdAt(now).updatedAt(now).build(),

            PFLEmailTemplateDAO.builder()
                .key("manual_ready_pickup")
                .label("Objednávka připravena k vyzvednutí")
                .subject("Vaše objednávka ##VARSYMBOL## je připravena – pofil.cz")
                .body("Vaše objednávka číslo <b>##VARSYMBOL##</b> je připravena k vyzvednutí v našem obchodě.<br>\n"
                    + "Vyzvedněte si ji nejdéle do 7 dnů.<br>\n"
                    + "V případě, že si svou objednávku nevyberete do 7 dnů, bude automaticky stornována.\n"
                    + "<br><br>\n"
                    + "pofil.cz")
                .variables(List.of("##VARSYMBOL##"))
                .type("MANUAL").active(true).createdAt(now).updatedAt(now).build(),

            PFLEmailTemplateDAO.builder()
                .key("manual_shipped_cod_dispatch")
                .label("Odeslání na dobírku")
                .subject("Vaše objednávka ##VARSYMBOL## byla odeslána – pofil.cz")
                .body("Odeslání na dobírku\n"
                    + "Vaše objednávka ##VARSYMBOL## byla odeslána.\n"
                    + "Očekávejte ji v nejbližší době.\n"
                    + "Identifikační kód balíku: ##KODBALIKU##\n\n"
                    + "pofil.cz")
                .variables(List.of("##VARSYMBOL##", "##KODBALIKU##"))
                .type("MANUAL").active(true).createdAt(now).updatedAt(now).build(),

            PFLEmailTemplateDAO.builder()
                .key("manual_payment_inquiry")
                .label("Dotaz na platbu")
                .subject("Dotaz na platbu – pofil.cz")
                .body("Dobrý den,\n"
                    + "do dnešního dne jsme neobdrželi platbu za Vaší objednávku. "
                    + "Prosíme o kontrolu platby, nebo uhrazení objednávky. "
                    + "Děkujeme a s pozdravem pofil.cz")
                .variables(List.of())
                .type("MANUAL").active(true).createdAt(now).updatedAt(now).build(),

            PFLEmailTemplateDAO.builder()
                .key("manual_bank_raiffeisen")
                .label("Platba – Raiffeisen bank")
                .subject("Platební informace – pofil.cz")
                .body("Vážený zákazníku,\n"
                    + "děkujeme Vám za Vaší objednávku.<br>"
                    + "Vzhledem k druhu objednaného zboží je výše poštovného <b>##POSTOVNE##</b>.<br>\n"
                    + "Vaše objednávka byla přijata.<br>\n"
                    + "<br>\n"
                    + "Platbu uhraďte ve prospěch účtu: <b>1027510400/5500 RaiffeisenBank, Mladá Boleslav</b><br>\n"
                    + "Částka: <b>##CASTKA##</b><br>\n"
                    + "Variabilní symbol: <b>##VARSYMBOL##</b><br>\n"
                    + "Nejpozději do: <b>##SPLATNOST##</b><br>\n"
                    + "<br>\n"
                    + "pofil.cz")
                .variables(List.of("##POSTOVNE##", "##CASTKA##", "##VARSYMBOL##", "##SPLATNOST##"))
                .type("MANUAL").active(true).createdAt(now).updatedAt(now).build(),

            PFLEmailTemplateDAO.builder()
                .key("manual_registered_mail_note")
                .label("Cenné psaní – poznámka")
                .subject("Informace o zásilce – pofil.cz")
                .body("Dobrý den, na předešlý email neberte zřetel, pohlednice byly odeslané jako cenné psaní.")
                .variables(List.of())
                .type("MANUAL").active(true).createdAt(now).updatedAt(now).build(),

            PFLEmailTemplateDAO.builder()
                .key("manual_personal_pickup_hours")
                .label("Osobní vyzvednutí – otevírací doba")
                .subject("Vaše objednávka je připravena k vyzvednutí – pofil.cz")
                .body("Dobrý den, Vaše objednávka je připravena k osobnímu vyzvednutí, "
                    + "vyzvednout můžete po–pá 9:00–16:30 hod nebo sobota 13:00–16:30 hod, "
                    + "kromě svátků. S pozdravem pofil.cz")
                .variables(List.of())
                .type("MANUAL").active(true).createdAt(now).updatedAt(now).build(),

            PFLEmailTemplateDAO.builder()
                .key("manual_order_cancelled")
                .label("Zrušení objednávky")
                .subject("Zrušení objednávky – pofil.cz")
                .body("Dobrý den, pro neuhrazení rušíme Vaší objednávku, "
                    + "děkujeme za pochopení. Nábytek Spomyšl s.r.o.")
                .variables(List.of())
                .type("MANUAL").active(true).createdAt(now).updatedAt(now).build(),

            PFLEmailTemplateDAO.builder()
                .key("manual_fio_iban")
                .label("Číslo účtu FIO + IBAN")
                .subject("Platební údaje – pofil.cz")
                .body("Číslo účtu: 2800144036/2010 Fio bank\n"
                    + "uvádět jako vnitrostátní platbu\n"
                    + "IBAN:\n"
                    + "CZ9520100000002800144036\n"
                    + "BIC/SWIFT:\n"
                    + "FIOBCZPPXXX")
                .variables(List.of())
                .type("MANUAL").active(true).createdAt(now).updatedAt(now).build(),

            PFLEmailTemplateDAO.builder()
                .key("manual_parcel_tracking")
                .label("Sledování zásilky – Česká pošta")
                .subject("Sledování Vaší zásilky – pofil.cz")
                .body("Vaši zásilku ##KODBALIKU## můžete sledovat na adrese:\n"
                    + "https://www.postaonline.cz/trackandtrace/-/zasilka/cislo?parcelNumbers=##KODBALIKU##")
                .variables(List.of("##KODBALIKU##"))
                .type("MANUAL").active(true).createdAt(now).updatedAt(now).build()
        );

        repository.saveAll(templates);
    }

    @Override
    public List<PFLEmailTemplateDTO> getAll() {
        return repository.findAllByOrderByTypeAscLabelAsc().stream()
            .map(this::toDTO)
            .collect(Collectors.toList());
    }

    @Override
    public Optional<PFLEmailTemplateDTO> getById(String id) {
        return repository.findById(id).map(this::toDTO);
    }

    @Override
    public PFLEmailTemplateDTO update(String id, PFLEmailTemplateDTO dto) {
        PFLEmailTemplateDAO dao = repository.findById(id)
            .orElseThrow(() -> new RuntimeException("Email template not found: " + id));
        dao.setSubject(dto.getSubject());
        dao.setBody(dto.getBody());
        dao.setLabel(dto.getLabel());
        dao.setActive(dto.isActive());
        dao.setUpdatedAt(Instant.now().getEpochSecond());
        return toDTO(repository.save(dao));
    }

    private PFLEmailTemplateDTO toDTO(PFLEmailTemplateDAO dao) {
        return PFLEmailTemplateDTO.builder()
            .id(dao.getId())
            .key(dao.getKey())
            .label(dao.getLabel())
            .subject(dao.getSubject())
            .body(dao.getBody())
            .variables(dao.getVariables())
            .type(dao.getType())
            .active(dao.isActive())
            .createdAt(dao.getCreatedAt())
            .updatedAt(dao.getUpdatedAt())
            .build();
    }
}
