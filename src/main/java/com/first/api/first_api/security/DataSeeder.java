package com.first.api.first_api.security;

import com.first.api.first_api.importacion.ArgentineDataNormalizer;
import com.first.api.first_api.models.*;
import com.first.api.first_api.repositories.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

@Component
@ConditionalOnProperty(name = "app.seeder.enabled", havingValue = "true", matchIfMissing = false)
@SuppressWarnings("null")
public class DataSeeder implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DataSeeder.class);

    @Value("${app.admin.email:martinnzlm@gmail.com}")
    private String adminEmail;

    @Value("${app.admin.nombre:Administrador}")
    private String adminNombre;

    @Value("${app.admin.password:SegurAPI_Admin_2026!#9}")
    private String adminPassword;

    @Autowired
    private UsuarioRepository usuarioRepository;
    @Autowired
    private CompaniaRepository companiaRepository;
    @Autowired
    private RamoRepository ramoRepository;
    @Autowired
    private ProvinciaRepository provinciaRepository;
    @Autowired
    private LocalidadRepository localidadRepository;
    @Autowired
    private ClienteRepository clienteRepository;
    @Autowired
    private PolizaRepository polizaRepository;
    @Autowired
    private PasswordEncoder passwordEncoder;

    @Override
    @Transactional
    public void run(String... args) throws Exception {
        cargarGeografia();
        cargarUsuarioAdmin();
        cargarDatosComerciales();
        sanearDatosExistentes();
    }

    private void sanearDatosExistentes() {
        int vencidas = polizaRepository.desactivarPolizasVencidas(LocalDate.now());
        int fechasMapfre = polizaRepository.normalizarFechasEmisionHistoricasMapfre();

        int clientesSaneados = 0;
        for (Cliente c : clienteRepository.findAll()) {
            boolean mod = false;
            if (ArgentineDataNormalizer.hasCorruptedSpanishChars(c.getNombre())) {
                c.setNombre(ArgentineDataNormalizer.sanitizeCorruptedSpanishChars(c.getNombre()));
                mod = true;
            }
            if (ArgentineDataNormalizer.hasCorruptedSpanishChars(c.getApellido())) {
                c.setApellido(ArgentineDataNormalizer.sanitizeCorruptedSpanishChars(c.getApellido()));
                mod = true;
            }
            if (ArgentineDataNormalizer.hasCorruptedSpanishChars(c.getDireccion())) {
                c.setDireccion(ArgentineDataNormalizer.sanitizeCorruptedSpanishChars(c.getDireccion()));
                mod = true;
            }
            if (mod) {
                clienteRepository.save(c);
                clientesSaneados++;
            }
        }

        if (vencidas > 0 || fechasMapfre > 0 || clientesSaneados > 0) {
            log.info("Saneamiento inicial completado: {} pólizas vencidas desactivadas, {} fechas Mapfre normalizadas, {} clientes con codificación reparada.",
                    vencidas, fechasMapfre, clientesSaneados);
        }
    }

    private void cargarGeografia() {
        if (provinciaRepository.count() == 0) {
            Provincia p1 = new Provincia();
            p1.setNombre("Buenos Aires");
            provinciaRepository.save(p1);

            Localidad l1 = new Localidad();
            l1.setNombre("Coronel Pringles");
            l1.setProvincia(p1);
            Localidad l2 = new Localidad();
            l2.setNombre("Bahía Blanca");
            l2.setProvincia(p1);
            localidadRepository.saveAll(List.of(l1, l2));
        }
    }

    private void cargarUsuarioAdmin() {
        if (usuarioRepository.findByEmail(adminEmail).isEmpty()) {
            Usuario admin = new Usuario();
            admin.setEmail(adminEmail);
            admin.setNombre(adminNombre);
            admin.setPassword(passwordEncoder.encode(adminPassword));
            admin.setRol(Rol.ADMIN);
            admin.setActivo(true);
            admin.setPlan("PREMIUM");

            usuarioRepository.save(admin);
        }
    }

    private void cargarDatosComerciales() {
        List<String> nombresCompanias = Arrays.asList(
            "Federación Patronal Seguros", "Sancor Seguros", "La Caja de Ahorro y Seguro",
            "Seguros Rivadavia", "San Cristóbal Seguros", "Mercantil Andina", "La Segunda",
            "Zurich Argentina", "Allianz Argentina", "Mapfre Argentina", "La Holando Sudamericana",
            "Provincia Seguros", "Nación Seguros", "Libra Seguros", "El Norte Seguros",
            "La Perseverancia Seguros", "Cooperación Seguros", "MetLife Seguros", "SMG LIFE",
            "Galeno Life", "Prudential Seguros", "Zurich International Life", "La Estrella",
            "Orígenes Seguros", "Binaria Seguros de Vida", "Prevención ART", "Asociart ART",
            "Provincia ART", "Galeno ART", "Experta ART", "Swiss Medical ART", "La Segunda ART",
            "Aseguradores de Cauciones", "Afianzadora Latinoamericana", "Crédito y Caución", "Insur",
            "Noble Seguros"
        );

        List<String> existentesCompanias = companiaRepository.findAll().stream().map(Compania::getNombre).collect(Collectors.toList());
        for (String nombre : nombresCompanias) {
            if (!existentesCompanias.contains(nombre) && !existentesCompanias.contains(nombre.replace(" Seguros", ""))) {
                Compania c = new Compania();
                c.setNombre(nombre);
                companiaRepository.save(c);
            }
        }

        List<String> nombresRamos = Arrays.asList(
            "Automotores", "Motovehículos", "Combinado Familiar", "Integral de Comercio / Consorcio",
            "Incendio", "Transporte (Cascos y Carga)", "Caución", "Responsabilidad Civil",
            "Riesgos Agrícolas / Granizo", "Técnico", "Crédito", "Vida Individual",
            "Vida Colectivo", "Vida Obligatorio", "Accidentes Personales (AP)", "Retiro",
            "Sepelio", "Riesgos del Trabajo (ART)", "Salud"
        );

        List<String> existentesRamos = ramoRepository.findAll().stream().map(Ramo::getNombre).collect(Collectors.toList());
        for (String nombre : nombresRamos) {
            if (!existentesRamos.contains(nombre) && !existentesRamos.contains(nombre.replace("Automotores", "Automotor"))) {
                Ramo r = new Ramo();
                r.setNombre(nombre);
                ramoRepository.save(r);
            }
        }
    }
}
