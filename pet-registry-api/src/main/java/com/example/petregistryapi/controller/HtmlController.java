package com.example.petregistryapi.controller;

import com.example.petregistryapi.dto.ServiceResponse;
import com.example.petregistryapi.service.CatalogService;
import com.example.petregistryapi.service.HealthService;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.util.HtmlUtils;

@RestController
public class HtmlController {
    private final HealthService healthService;
    private final CatalogService catalogService;

    public HtmlController(HealthService healthService, CatalogService catalogService) {
        this.healthService = healthService;
        this.catalogService = catalogService;
    }

    @GetMapping(value = "/", produces = MediaType.TEXT_HTML_VALUE)
    public String hello() {
        return """
                <!DOCTYPE html>
                <html lang="lt">
                <head><meta charset="UTF-8"><title>Pet Registry</title></head>
                <body>
                  <h1>Pet Registry</h1>
                  <p>Status: UP</p>
                  <p>Šeimininkai: %d</p>
                  <p><a href="/api/health">Health check</a></p>
                  <p><a href="/view/services">Paslaugų lentelė</a></p>

                  <h2>Šeimininkai</h2>
                  <ul>
                    <li><a href="/api/owners">Visi šeimininkai</a></li>
                    <li><a href="/api/owners?search=jon">Paieška: jon</a></li>
                    <li><a href="/api/owners/7">Šeimininkas 7</a></li>
                    <li><a href="/api/owners/7/pets">Šeimininko 7 gyvūnai</a></li>
                    <li><a href="/api/owners/7/reservations">Šeimininko 7 rezervacijos</a></li>
                  </ul>

                  <h2>Prižiūrėtojai</h2>
                  <ul>
                    <li><a href="/api/caretakers">Visi prižiūrėtojai</a></li>
                    <li><a href="/api/caretakers?companyId=1">Įmonės 1 prižiūrėtojai</a></li>
                    <li><a href="/api/caretakers/4">Prižiūrėtojas 4</a></li>
                    <li><a href="/api/caretakers/4/reservations">Prižiūrėtojo 4 rezervacijos</a></li>
                  </ul>

                  <h2>Gyvūnai, paslaugos, rezervacijos</h2>
                  <ul>
                    <li><a href="/api/pets/1">Gyvūnas 1</a></li>
                    <li><a href="/api/services">Užsakomos paslaugos</a></li>
                    <li><a href="/api/services?type=GROOMING">Tik GROOMING paslaugos</a></li>
                    <li><a href="/api/services/2">Paslauga 2</a></li>
                    <li><a href="/api/services/2/caretakers">Kas atlieka paslaugą 2</a></li>
                    <li><a href="/api/reservations/1">Rezervacija 1</a></li>
                  </ul>
                </body>
                </html>
                """.formatted(healthService.ownerCount());
    }

    @GetMapping(value = "/view/services", produces = MediaType.TEXT_HTML_VALUE)
    public String viewServices() {
        StringBuilder rows = new StringBuilder();
        for (ServiceResponse service : catalogService.getCatalog()) {
            rows.append("<tr>")
                    .append(cell(service.title()))
                    .append(cell(service.type()))
                    .append(cell(service.price()))
                    .append(cell(service.companyName()))
                    .append("</tr>\n");
        }

        return """
                <!DOCTYPE html>
                <html lang="lt">
                <head><meta charset="UTF-8"><title>Paslaugos</title></head>
                <body>
                  <p><a href="/">← Pradžia</a></p>
                  <h1>Paslaugos</h1>
                  <table>
                    <tr><th>Pavadinimas</th><th>Tipas</th><th>Kaina</th><th>Įmonė</th></tr>
                    %s
                  </table>
                </body>
                </html>
                """.formatted(rows);
    }

    // One table cell. Escaping stops database text from being read as HTML.
    private String cell(Object value) {
        return "<td>" + HtmlUtils.htmlEscape(String.valueOf(value), "UTF-8") + "</td>";
    }
}
