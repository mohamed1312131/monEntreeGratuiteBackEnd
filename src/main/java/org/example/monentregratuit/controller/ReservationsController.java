package org.example.monentregratuit.controller;

import jakarta.validation.Valid;
import jakarta.servlet.http.HttpServletRequest;
import org.example.monentregratuit.DTO.ResRevDTO;
import org.example.monentregratuit.DTO.ReservationsDTO;
import org.example.monentregratuit.entity.ReservationStatus;
import org.example.monentregratuit.entity.Reservations;
import org.example.monentregratuit.service.ReservationService;
import org.example.monentregratuit.service.RecaptchaService;
import org.example.monentregratuit.service.UserVisitService;
import org.example.monentregratuit.util.InputSanitizer;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.view.RedirectView;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/reservations")
public class ReservationsController {
    private final ReservationService reservationService;
    private final UserVisitService userVisitService;
    private final RecaptchaService recaptchaService;

    @org.springframework.beans.factory.annotation.Value("${app.frontend.url}")
    private String frontendUrl;

    public ReservationsController(ReservationService reservationService, UserVisitService userVisitService, RecaptchaService recaptchaService) {
        this.reservationService = reservationService;
        this.userVisitService = userVisitService;
        this.recaptchaService = recaptchaService;
    }

    @GetMapping
    public List<Reservations> getAllReservations() {
        return reservationService.getAllReservations();
    }

    @GetMapping("/latest")
    public List<Reservations> getLatestReservations(@RequestParam(defaultValue = "10") int limit) {
        return reservationService.getLatestReservations(limit);
    }

    @GetMapping("/{id}")
    public Reservations getReservationById(@PathVariable long id) {
        return reservationService.getReservationById(id);
    }

    @PostMapping
    public ResponseEntity<?> createReservation(@Valid @RequestBody ReservationsDTO reservationDTO, HttpServletRequest request) {
        try {
            reservationDTO.setIpAddress(resolveClientIpAddress(request));

            // Validate reCAPTCHA if token is provided
            String recaptchaToken = reservationDTO.getRecaptchaToken();
            if (recaptchaToken != null && !recaptchaToken.isEmpty()) {
                if (!recaptchaService.verifyRecaptcha(recaptchaToken)) {
                    Map<String, String> errorResponse = new HashMap<>();
                    errorResponse.put("error", "reCAPTCHA verification failed. Please try again.");
                    return ResponseEntity.status(400).body(errorResponse);
                }
            }

            // Sanitize inputs
            if (reservationDTO.getNom() != null) {
                reservationDTO.setNom(InputSanitizer.sanitizeName(reservationDTO.getNom()));
            }
            if (reservationDTO.getPrenom() != null) {
                reservationDTO.setPrenom(InputSanitizer.sanitizeName(reservationDTO.getPrenom()));
            }
            if (reservationDTO.getEmail() != null) {
                String email = InputSanitizer.sanitizeEmail(reservationDTO.getEmail());
                
                // Validate email format
                if (!InputSanitizer.isValidEmail(email)) {
                    Map<String, String> errorResponse = new HashMap<>();
                    errorResponse.put("error", "Invalid email format.");
                    return ResponseEntity.status(400).body(errorResponse);
                }
                
                // Block disposable emails
                if (InputSanitizer.isDisposableEmail(email)) {
                    Map<String, String> errorResponse = new HashMap<>();
                    errorResponse.put("error", "Disposable email addresses are not allowed.");
                    return ResponseEntity.status(400).body(errorResponse);
                }
                
                reservationDTO.setEmail(email);
            }
            if (reservationDTO.getTelephone() != null) {
                String phone = InputSanitizer.sanitizePhone(reservationDTO.getTelephone());
                if (!InputSanitizer.isValidPhone(phone)) {
                    Map<String, String> errorResponse = new HashMap<>();
                    errorResponse.put("error", "Invalid phone number format.");
                    return ResponseEntity.status(400).body(errorResponse);
                }
                reservationDTO.setTelephone(phone);
            }
            if (reservationDTO.getSmsNumber() != null) {
                reservationDTO.setSmsNumber(InputSanitizer.sanitizePhone(reservationDTO.getSmsNumber()));
            }
            if (reservationDTO.getVille() != null) {
                reservationDTO.setVille(InputSanitizer.sanitizeName(reservationDTO.getVille()));
            }

            Reservations createdReservation = reservationService.createReservation(reservationDTO);
            return ResponseEntity.status(201).body(createdReservation);
        } catch (IllegalArgumentException e) {
            // Return 409 Conflict for duplicate reservations
            Map<String, String> errorResponse = new HashMap<>();
            errorResponse.put("error", e.getMessage());
            return ResponseEntity.status(409).body(errorResponse);
        }
    }

    @PutMapping("/{id}")
    public Reservations updateReservation(@PathVariable long id, @RequestBody Reservations reservation) {
        return reservationService.updateReservation(id, reservation);
    }

    @DeleteMapping("/{id}")
    public void deleteReservation(@PathVariable long id) {
        reservationService.deleteReservation(id);
    }
    @GetMapping("/stats/{year}")
    public ResponseEntity<List<Map<String, Object>>> getReservationsByCountry(@PathVariable int year) {
        List<Object[]> results = reservationService.getReservationsByCountryAndYear(year);
        List<Map<String, Object>> response = results.stream().map(obj -> {
            Map<String, Object> map = new HashMap<>();
            map.put("country", obj[0]);
            map.put("count", obj[1]);
            return map;
        }).collect(Collectors.toList());
        return ResponseEntity.ok(response);
    }
    @GetMapping("/statsByAge")
    public Map<String, Long> getReservationsByAgeCategory(
            @RequestParam int year,
            @RequestParam String country) {

        List<Reservations> reservations = reservationService.findByYearAndCountry(year, country);

        // Group by AgeCategory and count occurrences
        return reservations.stream()
                .collect(Collectors.groupingBy(
                        res -> res.getAgeCategory().toString(),
                        Collectors.counting()
                ));
    }
    @GetMapping("/count/{foireId}")
    public ResponseEntity<Long> countReservationsByFoireId(@PathVariable Long foireId) {
        long count = reservationService.countReservationsByFoireId(foireId);
        return ResponseEntity.ok(count);
    }

    @GetMapping("/GetAll")
    public List<ResRevDTO> getAllReservationsDTO(@RequestParam(required = false) Long foireId) {
        return reservationService.getAllReservationsDTO(foireId);
    }
    @PutMapping("/{id}/status")
    public ResponseEntity<Reservations> updateReservationStatus(@PathVariable Long id, @RequestParam ReservationStatus status) {
        Reservations updatedReservation = reservationService.setReservationStatus(id, status);
        return ResponseEntity.ok(updatedReservation);
    }

    @PutMapping("/status")
    public ResponseEntity<List<Reservations>> updateReservationsStatus(@RequestBody List<Long> ids, @RequestParam ReservationStatus status) {
        List<Reservations> updatedReservations = reservationService.setReservationsStatus(ids, status);
        return ResponseEntity.ok(updatedReservations);
    }
    @PutMapping("/{id}/sendConfirmationEmail")
    public ResponseEntity<Void> sendConfirmationEmail(@PathVariable Long id) {
        Reservations reservation = reservationService.getReservationById(id);
        reservationService.sendConfirmationEmail(reservation);
        return ResponseEntity.ok().build();
    }
    @GetMapping("/confirm/{id}")
    public RedirectView confirmReservation(@PathVariable Long id) {
        reservationService.setReservationStatus(id, ReservationStatus.CONFIRMED);
        return new RedirectView(frontendUrl + "/confirmation-success"); // Redirect to a success page
    }
    @PutMapping("/sendConfirmationEmails")
    public ResponseEntity<Void> sendConfirmationEmails(@RequestBody List<Long> reservationIds) {
        reservationService.sendConfirmationEmails(reservationIds);
        return ResponseEntity.ok().build();
    }
    @GetMapping("/monthly-data")
    public Map<String, Object> getMonthlyData(@RequestParam int year) {
        List<Long> monthlyUserEntries = userVisitService.getMonthlyUserEntries(year);
        List<Long> monthlyReservations = reservationService.getMonthlyReservations(year);

        Map<String, Object> response = new HashMap<>();
        response.put("year", year);
        response.put("monthlyUserEntries", monthlyUserEntries);
        response.put("monthlyReservations", monthlyReservations);

        return response;
    }

    @GetMapping("/export-csv")
    public ResponseEntity<String> exportReservationsToCSV() {
        List<Reservations> reservations = reservationService.getAllReservations();
        
        StringBuilder csv = new StringBuilder();
        csv.append("ID,Name,Email,Phone,IP Address,City,Interests,VIP Project,Age Category,Selected Date,Selected Time,Status,Created At,Reservation Date,Foire ID,Foire Name\n");
        
        for (Reservations r : reservations) {
            csv.append(String.format("%d,\"%s\",\"%s\",\"%s\",\"%s\",\"%s\",\"%s\",\"%s\",\"%s\",\"%s\",\"%s\",\"%s\",\"%s\",\"%s\",%d,\"%s\"\n",
                r.getId(),
                r.getName() != null ? r.getName().replace("\"", "\"\"") : "",
                r.getEmail() != null ? r.getEmail().replace("\"", "\"\"") : "",
                r.getPhone() != null ? r.getPhone().replace("\"", "\"\"") : "",
                r.getIpAddress() != null ? r.getIpAddress().replace("\"", "\"\"") : "",
                r.getCity() != null ? r.getCity().replace("\"", "\"\"") : "",
                formatInterestsForCsv(r.getInterests()),
                r.getVipProjectDescription() != null ? r.getVipProjectDescription().replace("\"", "\"\"") : "",
                r.getAgeCategory() != null ? r.getAgeCategory().toString() : "",
                r.getSelectedDate() != null ? r.getSelectedDate() : "NULL",
                r.getSelectedTime() != null ? r.getSelectedTime() : "NULL",
                r.getStatus() != null ? r.getStatus().toString() : "",
                r.getCreatedAt() != null ? r.getCreatedAt().toString() : "",
                r.getReservationDate() != null ? r.getReservationDate().toString() : "",
                r.getFoire() != null ? r.getFoire().getId() : 0,
                r.getFoire() != null && r.getFoire().getName() != null ? r.getFoire().getName().replace("\"", "\"\"") : ""
            ));
        }
        
        return ResponseEntity.ok()
            .header("Content-Type", "text/csv; charset=UTF-8")
            .header("Content-Disposition", "attachment; filename=reservations_export.csv")
            .body(csv.toString());
    }

    private String resolveClientIpAddress(HttpServletRequest request) {
        String[] headerNames = {
            "CF-Connecting-IP",
            "X-Forwarded-For",
            "X-Real-IP",
            "Forwarded"
        };

        for (String headerName : headerNames) {
            String value = request.getHeader(headerName);
            String ipAddress = extractIpFromHeader(headerName, value);
            if (ipAddress != null) {
                return ipAddress;
            }
        }

        return normalizeIpAddress(request.getRemoteAddr());
    }

    private String extractIpFromHeader(String headerName, String value) {
        if (value == null || value.trim().isEmpty() || "unknown".equalsIgnoreCase(value.trim())) {
            return null;
        }

        String candidate = value;
        if ("X-Forwarded-For".equalsIgnoreCase(headerName)) {
            candidate = value.split(",")[0];
        } else if ("Forwarded".equalsIgnoreCase(headerName)) {
            String firstForwardedEntry = value.split(",")[0];
            for (String part : firstForwardedEntry.split(";")) {
                String trimmedPart = part.trim();
                if (trimmedPart.toLowerCase().startsWith("for=")) {
                    candidate = trimmedPart.substring(4);
                    break;
                }
            }
        }

        return normalizeIpAddress(candidate);
    }

    private String normalizeIpAddress(String ipAddress) {
        if (ipAddress == null) {
            return null;
        }

        String normalized = ipAddress.trim().replace("\"", "");
        if (normalized.startsWith("[") && normalized.contains("]")) {
            normalized = normalized.substring(1, normalized.indexOf("]"));
        }
        if (normalized.isEmpty() || "unknown".equalsIgnoreCase(normalized)) {
            return null;
        }

        return normalized.length() <= 45 ? normalized : normalized.substring(0, 45);
    }
    
    private String formatInterestsForCsv(String interestsJson) {
        if (interestsJson == null || interestsJson.isEmpty()) {
            return "";
        }
        
        try {
            // Remove brackets and quotes from JSON array
            String cleaned = interestsJson.replace("[", "").replace("]", "").replace("\"", "");
            String[] interests = cleaned.split(",");
            
            // Map to readable labels
            java.util.Map<String, String> labels = new java.util.HashMap<>();
            labels.put("habitat_construction", "Habitat & Construction");
            labels.put("amenagement_interieur", "Aménagement Intérieur");
            labels.put("exterieurs_jardin", "Extérieurs & Jardin");
            labels.put("energies_confort", "Énergies & Confort");
            labels.put("gastronomie_terroir", "Gastronomie & Terroir");
            labels.put("loisirs_bien_etre", "Loisirs & Bien-être");
            labels.put("piscine_spa_exterieur", "Piscine, Spa & Aménagement Extérieur");
            labels.put("renovation_menuiserie_isolation", "Rénovation, Menuiserie & Isolation");
            labels.put("cuisine_bain_design", "Cuisine, Bain & Design Intérieur");
            labels.put("energies_renouvelables_chauffage", "Énergies Renouvelables & Chauffage");
            labels.put("mobilite_vehicules_loisirs", "Mobilité & Véhicules de Loisirs");
            labels.put("visite_simple", "Visite simple");
            labels.put("equipement_cuisine_gastronomie", "Équipement de cuisine & Gastronomie");
            labels.put("amenagement_exterieur_mobilier", "Aménagement extérieur & Mobilier");
            labels.put("parcs_jardins_espaces_verts", "Parcs, Jardins & Espaces verts");
            labels.put("visite_generale_culture_rurale", "Visite générale & Culture rurale");
            labels.put("habitat_ameublement_renovation", "Habitat, Ameublement & Rénovation");
            labels.put("amenagement_exterieur_mobilier_jardin", "Aménagement extérieur & Mobilier de jardin");
            labels.put("jardins_paysagisme_espaces_verts", "Jardins, Paysagisme & Espaces verts");
            labels.put("mobilites_auto_moto", "Mobilités & Auto-Moto");
            labels.put("artisanat_monde_decoration", "Artisanat du monde & Décoration");
            labels.put("village_international_culture", "Village International & Culture");
            labels.put("visite_generale_ambiance_foire", "Visite générale & Ambiance foire");
            labels.put("construction_gros_oeuvre", "Construction & Gros œuvre");
            labels.put("renovation_toiture", "Rénovation & Toiture");
            labels.put("chassis_isolation", "Châssis & Isolation");
            labels.put("energie_solaire_chauffage", "Énergie solaire & Chauffage");
            labels.put("cuisine_amenagement_interieur", "Cuisine & Aménagement intérieur");
            labels.put("jardin_exterieur", "Jardin & Extérieur");
            labels.put("aides_primes_renovation", "Aides & Primes rénovation");
            labels.put("inspiration_decouverte", "Inspiration & Découverte");
            
            StringBuilder result = new StringBuilder();
            for (int i = 0; i < interests.length; i++) {
                String interest = interests[i].trim();
                String label = labels.getOrDefault(interest, interest);
                result.append(label);
                if (i < interests.length - 1) {
                    result.append("; ");
                }
            }
            
            return result.toString().replace("\"", "\"\"");
        } catch (Exception e) {
            return interestsJson.replace("\"", "\"\"");
        }
    }

}
