package com.first.api.first_api.mappers;

import com.first.api.first_api.importacion.ArgentineDataNormalizer;
import com.first.api.first_api.models.Cliente;
import com.first.api.first_api.dtorequest.ClienteRequest;
import com.first.api.first_api.dtoresponse.ClienteResponse;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring", imports = {ArgentineDataNormalizer.class})
public interface ClienteMapper {
    
    @Mapping(source = "localidad.id", target = "localidadId")
    @Mapping(target = "nombre", expression = "java(ArgentineDataNormalizer.sanitizeCorruptedSpanishChars(cliente.getNombre()))")
    @Mapping(target = "apellido", expression = "java(ArgentineDataNormalizer.sanitizeCorruptedSpanishChars(cliente.getApellido()))")
    @Mapping(target = "direccion", expression = "java(ArgentineDataNormalizer.sanitizeCorruptedSpanishChars(cliente.getDireccion()))")
    ClienteResponse toResponse(Cliente cliente);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "localidad", ignore = true)
    @Mapping(target = "productor", ignore = true)
    @Mapping(target = "activo", ignore = true)
    Cliente toEntity(ClienteRequest dto);
}
