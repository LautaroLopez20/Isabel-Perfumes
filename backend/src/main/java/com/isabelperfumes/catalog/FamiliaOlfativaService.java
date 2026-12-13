package com.isabelperfumes.catalog;

import java.util.List;

import com.isabelperfumes.catalog.dto.FamiliaOlfativaRequest;
import com.isabelperfumes.catalog.dto.FamiliaOlfativaResponse;
import com.isabelperfumes.common.ConflictException;
import com.isabelperfumes.common.NotFoundException;

import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class FamiliaOlfativaService {

    private final FamiliaOlfativaRepository familiaOlfativaRepository;
    private final PerfumeRepository perfumeRepository;

    public FamiliaOlfativaService(FamiliaOlfativaRepository familiaOlfativaRepository,
                                  PerfumeRepository perfumeRepository) {
        this.familiaOlfativaRepository = familiaOlfativaRepository;
        this.perfumeRepository = perfumeRepository;
    }

    @Transactional(readOnly = true)
    public List<FamiliaOlfativaResponse> list() {
        return familiaOlfativaRepository.findAll(Sort.by("nombre")).stream()
                .map(this::toResponse)
                .toList();
    }

    public FamiliaOlfativaResponse create(FamiliaOlfativaRequest request) {
        String nombre = request.nombre().trim();
        if (familiaOlfativaRepository.existsByNombreIgnoreCase(nombre)) {
            throw new ConflictException("Ya existe una familia olfativa con ese nombre");
        }
        return toResponse(familiaOlfativaRepository.save(new FamiliaOlfativa(nombre)));
    }

    public FamiliaOlfativaResponse update(Long id, FamiliaOlfativaRequest request) {
        FamiliaOlfativa familia = find(id);
        String nombre = request.nombre().trim();
        if (familiaOlfativaRepository.existsByIdNotAndNombreIgnoreCase(id, nombre)) {
            throw new ConflictException("Ya existe otra familia olfativa con ese nombre");
        }
        familia.setNombre(nombre);
        return toResponse(familiaOlfativaRepository.save(familia));
    }

    public void delete(Long id) {
        FamiliaOlfativa familia = find(id);
        if (perfumeRepository.existsByFamiliaOlfativa_Id(id)) {
            throw new ConflictException(
                    "No se puede eliminar la familia olfativa: está en uso por uno o más perfumes");
        }
        familiaOlfativaRepository.delete(familia);
    }

    private FamiliaOlfativa find(Long id) {
        return familiaOlfativaRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Familia olfativa no encontrada"));
    }

    private FamiliaOlfativaResponse toResponse(FamiliaOlfativa familia) {
        return new FamiliaOlfativaResponse(familia.getId(), familia.getNombre());
    }
}
