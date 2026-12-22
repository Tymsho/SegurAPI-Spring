package com.first.api.first_api.mappers;

import com.first.api.first_api.importacion.ArgentineDataNormalizer;
import com.first.api.first_api.models.Poliza;
import com.first.api.first_api.dtorequest.PolizaRequest;
import com.first.api.first_api.dtoresponse.PolizaResponse;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import java.time.LocalDate;

@Mapper(componentModel = "spring", imports = {ArgentineDataNormalizer.class, LocalDate.class})
public interface PolizaMapper {

    @Mapping(source = "tomador.id", target = "clienteId")
    @Mapping(target = "nombreCliente", expression = "java(poliza.getTomador() != null ? ArgentineDataNormalizer.sanitizeCorruptedSpanishChars((poliza.getTomador().getNombre() != null && !poliza.getTomador().getNombre().isBlank() && !poliza.getTomador().getNombre().equals(\"-\")) ? poliza.getTomador().getNombre() + \" \" + poliza.getTomador().getApellido() : poliza.getTomador().getApellido()) : null)")
    @Mapping(target = "bienAsegurado", expression = "java(ArgentineDataNormalizer.sanitizeCorruptedSpanishChars(poliza.getBienAsegurado()))")
    @Mapping(target = "activo", expression = "java(poliza.isActivo() && (poliza.getFinVigencia() == null || !poliza.getFinVigencia().isBefore(LocalDate.now())))")
    @Mapping(target = "estadoVigencia", expression = "java((!poliza.isActivo() && (poliza.getFinVigencia() == null || !poliza.getFinVigencia().isBefore(LocalDate.now()))) ? \"ANULADA\" : ((poliza.getFinVigencia() != null && poliza.getFinVigencia().isBefore(LocalDate.now())) ? \"VENCIDA\" : \"ACTIVA\"))")
    @Mapping(source = "compania.id", target = "companiaId")
    @Mapping(source = "compania.nombre", target = "nombreCompania")
    @Mapping(source = "ramo.id", target = "ramoId")
    @Mapping(source = "ramo.nombre", target = "nombreRamo")
    PolizaResponse toResponse(Poliza poliza);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "tomador", ignore = true)
    @Mapping(target = "compania", ignore = true)
    @Mapping(target = "ramo", ignore = true)
    @Mapping(target = "productor", ignore = true)
    @Mapping(target = "activo", ignore = true)
    @Mapping(target = "documentoUrl", ignore = true)
    @Mapping(target = "nroEndoso", expression = "java(dto.getNroEndoso() != null ? dto.getNroEndoso() : 0)")
    Poliza toEntity(PolizaRequest dto);
}
