package com.first.api.first_api.services;

import com.first.api.first_api.models.*;
import com.first.api.first_api.dtorequest.PolizaRequest;
import com.first.api.first_api.dtoresponse.PolizaResponse;
import com.first.api.first_api.exceptions.BusinessRuleException;
import com.first.api.first_api.exceptions.DuplicateResourceException;
import com.first.api.first_api.exceptions.ResourceNotFoundException;
import com.first.api.first_api.repositories.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import java.time.LocalDate;
import java.util.Optional;
import com.first.api.first_api.importacion.ArgentineDataNormalizer;
import com.first.api.first_api.mappers.PolizaMapper;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
@SuppressWarnings("null")
public class PolizaService {

    @Autowired private PolizaRepository polizaRepository;
    @Autowired private ClienteRepository clienteRepository;
    @Autowired private UsuarioRepository usuarioRepository;
    @Autowired private RamoRepository ramoRepository;
    @Autowired private CompaniaRepository companiaRepository;
    @Autowired private PolizaMapper polizaMapper;

    // --- UTILIDAD: Obtener el Productor Logueado ---
    private String getEmailLogueado() {
        return SecurityContextHolder.getContext().getAuthentication().getName();
    }

    private Usuario getProductorLogueado() {
        String email = getEmailLogueado();
        return usuarioRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("Productor no autorizado o no encontrado"));
    }

    // --- MAPEO INVERSO (DTO a Entidad) ---
    private Poliza convertirAEntidad(PolizaRequest dto, String emailLogueado) {
        Poliza poliza = polizaMapper.toEntity(dto);

        // 1. Validar y asignar el Cliente (Garantizando que sea de SU cartera)
        Cliente tomador = clienteRepository.findByIdAndProductorEmail(dto.getClienteId(), emailLogueado)
                .orElseThrow(() -> new ResourceNotFoundException("El cliente no existe o no pertenece a tu cartera"));
        poliza.setTomador(tomador);

        // 2. Validar y asignar Ramo y Compañía
        Compania compania = companiaRepository.findById(dto.getCompaniaId())
                .orElseThrow(() -> new ResourceNotFoundException("Compañía no encontrada"));
        poliza.setCompania(compania);

        Ramo ramo = ramoRepository.findById(dto.getRamoId())
                .orElseThrow(() -> new ResourceNotFoundException("Ramo no encontrado"));
        poliza.setRamo(ramo);

        if (poliza.getFechaEmision() == null) {
            poliza.setFechaEmision(poliza.getInicioVigencia());
        }
        poliza.setBienAsegurado(ArgentineDataNormalizer.sanitizeCorruptedSpanishChars(poliza.getBienAsegurado()));
        if (poliza.getFinVigencia() != null && poliza.getFinVigencia().isBefore(LocalDate.now())) {
            poliza.setActivo(false);
        }
        
        return poliza;
    }

    // --- MÉTODOS DEL SERVICIO ---

    @Transactional
    public PolizaResponse guardarPoliza(PolizaRequest polizaDTO) {
        if (polizaDTO.getInicioVigencia() != null && polizaDTO.getFinVigencia() != null) {
            if (!polizaDTO.getFinVigencia().isAfter(polizaDTO.getInicioVigencia())) {
                throw new BusinessRuleException("La fecha de fin de vigencia debe ser posterior a la fecha de inicio");
            }
        }

        if (polizaDTO.getNroPza() != null && polizaRepository.existsByNroPza(polizaDTO.getNroPza())) {
            throw new DuplicateResourceException("Ya existe una póliza registrada con ese número");
        }

        String email = getEmailLogueado();
        Usuario productor = getProductorLogueado();

        Poliza poliza = convertirAEntidad(polizaDTO, email);
        
        // Sellamos la póliza con la firma del productor logueado
        poliza.setProductor(productor);
        
        Poliza guardada = polizaRepository.save(poliza);
        
        return polizaMapper.toResponse(guardada);
    }

    public Optional<PolizaResponse> buscarPorId(Long id) {
        // Solo puede buscarla si le pertenece a él
        return polizaRepository.findByIdAndProductorEmail(id, getEmailLogueado())
                .map(polizaMapper::toResponse);
    }

    public Page<PolizaResponse> obtenerMisPolizasActivas(String nroPza, Long clienteId, Long companiaId, Long ramoId, Boolean ocultarPremioCero, String estado, Pageable pageable) {
        String estadoNorm = "ACTIVAS";
        if (estado != null && !estado.isBlank()) {
            String upper = estado.trim().toUpperCase();
            if (upper.equals("INACTIVAS") || upper.equals("TODAS") || upper.equals("ACTIVAS")) {
                estadoNorm = upper;
            }
        }
        String nroPzaNorm = (nroPza != null && !nroPza.isBlank()) ? nroPza.trim() : null;
        return polizaRepository.findMisPolizasFiltradas(getEmailLogueado(), nroPzaNorm, clienteId, companiaId, ramoId, ocultarPremioCero, estadoNorm, pageable)
                .map(polizaMapper::toResponse);
    }

    public Page<PolizaResponse> obtenerMisPolizasActivas(String nroPza, Long clienteId, Long companiaId, Long ramoId, Boolean ocultarPremioCero, Pageable pageable) {
        return obtenerMisPolizasActivas(nroPza, clienteId, companiaId, ramoId, ocultarPremioCero, "ACTIVAS", pageable);
    }

    public Page<PolizaResponse> obtenerMisPolizasActivas(String nroPza, Long clienteId, Long companiaId, Long ramoId, Pageable pageable) {
        return obtenerMisPolizasActivas(nroPza, clienteId, companiaId, ramoId, false, "ACTIVAS", pageable);
    }

    @Transactional
    public void anularPoliza(Long id) {
        // Valida propiedad antes de anular
        Poliza poliza = polizaRepository.findByIdAndProductorEmail(id, getEmailLogueado())
                .orElseThrow(() -> new ResourceNotFoundException("Póliza no encontrada o acceso denegado"));
        
        poliza.setActivo(false);
        polizaRepository.save(poliza);
    }

    @Transactional
    public PolizaResponse actualizarPoliza(Long id, PolizaRequest detallesDTO) {
        String email = getEmailLogueado();

        // 1. Asegurar que la póliza a editar es suya
        Poliza polizaExistente = polizaRepository.findByIdAndProductorEmail(id, email)
                .orElseThrow(() -> new ResourceNotFoundException("Póliza no encontrada o acceso denegado"));

        if (detallesDTO.getInicioVigencia() != null && detallesDTO.getFinVigencia() != null) {
            if (!detallesDTO.getFinVigencia().isAfter(detallesDTO.getInicioVigencia())) {
                throw new BusinessRuleException("La fecha de fin de vigencia debe ser posterior a la fecha de inicio");
            }
        }

        if (detallesDTO.getNroPza() != null && polizaRepository.existsByNroPzaAndIdNot(detallesDTO.getNroPza(), id)) {
            throw new DuplicateResourceException("Ya existe una póliza registrada con ese número");
        }

        // 2. Mapear los datos nuevos validando las FK
        Poliza actualizacion = convertirAEntidad(detallesDTO, email);
        
        polizaExistente.setNroPza(actualizacion.getNroPza());
        polizaExistente.setInicioVigencia(actualizacion.getInicioVigencia());
        polizaExistente.setFinVigencia(actualizacion.getFinVigencia());
        if (actualizacion.getFechaEmision() != null) {
            polizaExistente.setFechaEmision(actualizacion.getFechaEmision());
        }
        polizaExistente.setTipoPago(actualizacion.getTipoPago());
        polizaExistente.setTipoFacturacion(actualizacion.getTipoFacturacion());
        polizaExistente.setBienAsegurado(actualizacion.getBienAsegurado());
        if (actualizacion.getNroEndoso() != null) polizaExistente.setNroEndoso(actualizacion.getNroEndoso());
        polizaExistente.setPremio(actualizacion.getPremio());
        
        polizaExistente.setTomador(actualizacion.getTomador());
        polizaExistente.setCompania(actualizacion.getCompania());
        polizaExistente.setRamo(actualizacion.getRamo());
        if (actualizacion.getFinVigencia() != null && actualizacion.getFinVigencia().isBefore(LocalDate.now())) {
            polizaExistente.setActivo(false);
        }

        Poliza polizaActualizada = polizaRepository.save(polizaExistente);
        
        return polizaMapper.toResponse(polizaActualizada);
    }

    public void verificarPropiedadPoliza(Long id) {
        String email = getEmailLogueado();
        if (polizaRepository.findByIdAndProductorEmail(id, email).isEmpty()) {
            throw new ResourceNotFoundException("Póliza no encontrada o acceso denegado");
        }
    }

    @Transactional
    public PolizaResponse actualizarDocumento(Long id, String documentoUrl) {
        String email = getEmailLogueado();
        Poliza poliza = polizaRepository.findByIdAndProductorEmail(id, email)
                .orElseThrow(() -> new ResourceNotFoundException("Póliza no encontrada o acceso denegado"));
        poliza.setDocumentoUrl(documentoUrl);
        poliza = polizaRepository.save(poliza);
        return polizaMapper.toResponse(poliza);
    }
}