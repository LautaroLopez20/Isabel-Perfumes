package com.isabelperfumes.imagen;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import com.isabelperfumes.catalog.Concentracion;
import com.isabelperfumes.catalog.FamiliaOlfativa;
import com.isabelperfumes.catalog.Genero;
import com.isabelperfumes.catalog.Perfume;
import com.isabelperfumes.catalog.PerfumeRepository;
import com.isabelperfumes.common.BadRequestException;
import com.isabelperfumes.common.NotFoundException;
import com.isabelperfumes.imagen.dto.ImagenOrdenRequest;
import com.isabelperfumes.imagen.dto.ImagenResponse;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.multipart.MultipartFile;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ImagenServiceTest {

    private static final long PERFUME_ID = 10L;

    private final PerfumeRepository perfumeRepository = mock(PerfumeRepository.class);
    private final ImagenRepository imagenRepository = mock(ImagenRepository.class);
    private final ImageStorage imageStorage = mock(ImageStorage.class);

    private final ImagenService service =
            new ImagenService(perfumeRepository, imagenRepository, imageStorage);

    private Perfume perfume() {
        FamiliaOlfativa familia = new FamiliaOlfativa("Fresca");
        familia.setId(1L);
        Perfume perfume = new Perfume("Aqua", "Marca", false, null, familia, Genero.UNISEX, 100,
                Concentracion.EDT, new BigDecimal("10000"), null, 5, false, false, null);
        perfume.setId(PERFUME_ID);
        return perfume;
    }

    private Imagen imagen(Long id, int orden, boolean principal) {
        Perfume perfume = perfume();
        Imagen imagen = new Imagen(perfume,
                "https://res.cloudinary.com/demo/image/upload/" + id + ".jpg",
                "isabel-perfumes/imagen-" + id, orden, principal);
        imagen.setId(id);
        return imagen;
    }

    private MultipartFile file(String nombre, String contentType) {
        return new MockMultipartFile("files", nombre, contentType, "contenido".getBytes());
    }

    private void stubPerfumeExists() {
        when(perfumeRepository.findById(PERFUME_ID)).thenReturn(Optional.of(perfume()));
    }

    @Test
    void uploadFirstImageBecomesPrincipal() {
        stubPerfumeExists();
        when(imagenRepository.findByPerfumeIdOrderByOrdenAsc(PERFUME_ID)).thenReturn(List.of());
        when(imageStorage.upload(any()))
                .thenReturn(new StoredImage("https://res.cloudinary.com/demo/a.jpg",
                        "isabel-perfumes/a"));

        List<ImagenResponse> responses =
                service.upload(PERFUME_ID, List.of(file("a.jpg", "image/jpeg")));

        assertEquals(1, responses.size());
        assertEquals(0, responses.get(0).orden());
        assertTrue(responses.get(0).principal());

        ArgumentCaptor<Imagen> captor = ArgumentCaptor.forClass(Imagen.class);
        verify(imagenRepository).save(captor.capture());
        assertTrue(captor.getValue().isPrincipal());
        assertEquals("isabel-perfumes/a", captor.getValue().getPublicId());
    }

    @Test
    void uploadKeepsExistingPrincipalAndOrdersAfterExisting() {
        stubPerfumeExists();
        Imagen principalExistente = imagen(1L, 0, true);
        when(imagenRepository.findByPerfumeIdOrderByOrdenAsc(PERFUME_ID))
                .thenReturn(List.of(principalExistente));
        when(imageStorage.upload(any()))
                .thenReturn(new StoredImage("https://res.cloudinary.com/demo/b.jpg",
                        "isabel-perfumes/b"));

        List<ImagenResponse> responses =
                service.upload(PERFUME_ID, List.of(file("b.png", "image/png")));

        assertEquals(1, responses.size());
        assertEquals(1, responses.get(0).orden());
        assertFalse(responses.get(0).principal());
        assertTrue(principalExistente.isPrincipal());
    }

    @Test
    void uploadContinuesAfterMaxOrdenWhenThereAreGapsFromDeletedImages() {
        stubPerfumeExists();
        // La imagen de orden 1 fue borrada: queda un hueco (0 y 2).
        Imagen principalExistente = imagen(1L, 0, true);
        Imagen conHueco = imagen(3L, 2, false);
        when(imagenRepository.findByPerfumeIdOrderByOrdenAsc(PERFUME_ID))
                .thenReturn(List.of(principalExistente, conHueco));
        when(imageStorage.upload(any()))
                .thenReturn(new StoredImage("https://res.cloudinary.com/demo/c.jpg",
                        "isabel-perfumes/c"));

        List<ImagenResponse> responses =
                service.upload(PERFUME_ID, List.of(file("c.jpg", "image/jpeg")));

        assertEquals(1, responses.size());
        assertEquals(3, responses.get(0).orden());
        assertFalse(responses.get(0).principal());
    }

    @Test
    void uploadRejectsMoreThanFiveImages() {
        stubPerfumeExists();
        List<Imagen> existentes = new ArrayList<>();
        for (long i = 1; i <= 4; i++) {
            existentes.add(imagen(i, (int) i - 1, i == 1));
        }
        when(imagenRepository.findByPerfumeIdOrderByOrdenAsc(PERFUME_ID))
                .thenReturn(existentes);

        List<MultipartFile> files = List.of(
                file("nueva1.jpg", "image/jpeg"),
                file("nueva2.jpg", "image/jpeg"));

        assertThrows(BadRequestException.class, () -> service.upload(PERFUME_ID, files));
        verify(imageStorage, never()).upload(any());
        verify(imagenRepository, never()).save(any(Imagen.class));
    }

    @Test
    void uploadRejectsSixFilesOnEmptyPerfume() {
        stubPerfumeExists();
        when(imagenRepository.findByPerfumeIdOrderByOrdenAsc(PERFUME_ID)).thenReturn(List.of());

        List<MultipartFile> files = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            files.add(file("f" + i + ".jpg", "image/jpeg"));
        }

        assertThrows(BadRequestException.class, () -> service.upload(PERFUME_ID, files));
        verify(imageStorage, never()).upload(any());
    }

    @Test
    void uploadAcceptsExactlyFiveImages() {
        stubPerfumeExists();
        when(imagenRepository.findByPerfumeIdOrderByOrdenAsc(PERFUME_ID)).thenReturn(List.of());
        when(imageStorage.upload(any())).thenAnswer(invocation -> {
            MultipartFile file = invocation.getArgument(0);
            return new StoredImage(
                    "https://res.cloudinary.com/demo/" + file.getOriginalFilename(),
                    "isabel-perfumes/" + file.getOriginalFilename());
        });
        List<MultipartFile> files = new ArrayList<>();
        for (int i = 1; i <= 5; i++) {
            files.add(file("perfume-" + i + ".jpg", "image/jpeg"));
        }

        List<ImagenResponse> responses = service.upload(PERFUME_ID, files);

        assertEquals(5, responses.size());
        assertEquals(List.of(0, 1, 2, 3, 4),
                responses.stream().map(ImagenResponse::orden).toList());
        assertTrue(responses.get(0).principal());
        assertEquals(1L, responses.stream().filter(ImagenResponse::principal).count());
        verify(imagenRepository, times(5)).save(any(Imagen.class));
    }

    @Test
    void uploadAcceptsFileByExtensionWhenContentTypeIsGeneric() {
        stubPerfumeExists();
        when(imagenRepository.findByPerfumeIdOrderByOrdenAsc(PERFUME_ID)).thenReturn(List.of());
        when(imageStorage.upload(any())).thenReturn(new StoredImage(
                "https://res.cloudinary.com/demo/generic.png", "isabel-perfumes/generic"));

        List<ImagenResponse> responses = service.upload(PERFUME_ID,
                List.of(file("perfume.PNG", "application/octet-stream")));

        assertEquals(1, responses.size());
        verify(imageStorage).upload(any());
    }

    @Test
    void uploadRejectsInvalidFileType() {
        stubPerfumeExists();
        when(imagenRepository.findByPerfumeIdOrderByOrdenAsc(PERFUME_ID)).thenReturn(List.of());

        MultipartFile notas = file("notas.txt", "text/plain");

        assertThrows(BadRequestException.class,
                () -> service.upload(PERFUME_ID, List.of(notas)));
        verify(imageStorage, never()).upload(any());
        verify(imagenRepository, never()).save(any(Imagen.class));
    }

    @Test
    void uploadRejectsGifEvenWithImageContentType() {
        stubPerfumeExists();
        when(imagenRepository.findByPerfumeIdOrderByOrdenAsc(PERFUME_ID)).thenReturn(List.of());

        MultipartFile gif = file("animacion.gif", "image/gif");

        assertThrows(BadRequestException.class,
                () -> service.upload(PERFUME_ID, List.of(gif)));
        verify(imageStorage, never()).upload(any());
    }

    @Test
    void uploadRejectsFileBiggerThanTenMb() {
        stubPerfumeExists();
        when(imagenRepository.findByPerfumeIdOrderByOrdenAsc(PERFUME_ID)).thenReturn(List.of());

        MultipartFile gigante = new MockMultipartFile("files", "grande.jpg", "image/jpeg",
                new byte[(int) ImagenService.MAX_TAMANIO_BYTES + 1]);

        assertThrows(BadRequestException.class,
                () -> service.upload(PERFUME_ID, List.of(gigante)));
        verify(imageStorage, never()).upload(any());
    }

    @Test
    void uploadRejectsMissingPerfume() {
        when(perfumeRepository.findById(PERFUME_ID)).thenReturn(Optional.empty());

        assertThrows(NotFoundException.class,
                () -> service.upload(PERFUME_ID, List.of(file("a.jpg", "image/jpeg"))));
    }

    @Test
    void uploadRejectsEmptyFileList() {
        stubPerfumeExists();

        assertThrows(BadRequestException.class, () -> service.upload(PERFUME_ID, List.of()));
    }

    @Test
    void uploadCleansUpAlreadyUploadedFilesWhenStorageFails() {
        stubPerfumeExists();
        when(imagenRepository.findByPerfumeIdOrderByOrdenAsc(PERFUME_ID)).thenReturn(List.of());
        when(imageStorage.upload(any()))
                .thenReturn(new StoredImage("https://res.cloudinary.com/demo/first.jpg",
                        "isabel-perfumes/first"))
                .thenThrow(new ImageStorageException("Cloudinary caído"));

        assertThrows(ImageStorageException.class, () -> service.upload(PERFUME_ID,
                List.of(file("one.jpg", "image/jpeg"), file("two.jpg", "image/jpeg"))));

        verify(imageStorage).delete("isabel-perfumes/first");
        verify(imagenRepository, never()).save(any(Imagen.class));
    }

    @Test
    void deleteRemovesRowAndCloudinaryAsset() {
        Imagen principal = imagen(1L, 0, true);
        Imagen hermana = imagen(2L, 1, false);
        Imagen tercera = imagen(3L, 2, false);
        when(imagenRepository.findById(1L)).thenReturn(Optional.of(principal));
        when(imagenRepository.findByPerfumeIdOrderByOrdenAsc(PERFUME_ID))
                .thenReturn(List.of(principal, hermana, tercera));

        service.delete(1L);

        verify(imagenRepository).delete(principal);
        verify(imageStorage).delete("isabel-perfumes/imagen-1");
        // La de menor orden entre las restantes queda como principal.
        assertTrue(hermana.isPrincipal());
        assertFalse(tercera.isPrincipal());
    }

    @Test
    void deleteNonPrincipalKeepsCurrentPrincipal() {
        Imagen principal = imagen(1L, 0, true);
        Imagen noPrincipal = imagen(2L, 1, false);
        when(imagenRepository.findById(2L)).thenReturn(Optional.of(noPrincipal));
        when(imagenRepository.findByPerfumeIdOrderByOrdenAsc(PERFUME_ID))
                .thenReturn(List.of(principal, noPrincipal));

        service.delete(2L);

        verify(imagenRepository).delete(noPrincipal);
        verify(imageStorage).delete("isabel-perfumes/imagen-2");
        assertTrue(principal.isPrincipal());
        assertFalse(noPrincipal.isPrincipal());
    }

    @Test
    void deleteWithoutPublicIdDoesNotCallStorage() {
        Imagen sinPublicId = new Imagen(perfume(), "https://img/sin-public-id.jpg", null, 0, true);
        sinPublicId.setId(5L);
        when(imagenRepository.findById(5L)).thenReturn(Optional.of(sinPublicId));
        when(imagenRepository.findByPerfumeIdOrderByOrdenAsc(PERFUME_ID))
                .thenReturn(List.of(sinPublicId));

        service.delete(5L);

        verify(imagenRepository).delete(sinPublicId);
        verify(imageStorage, never()).delete(anyString());
    }

    @Test
    void deleteNonPrincipalWithoutAnyPrincipalPromotesLowestOrder() {
        Imagen primera = imagen(1L, 0, false);
        Imagen borrada = imagen(2L, 1, false);
        Imagen tercera = imagen(3L, 2, false);
        when(imagenRepository.findById(2L)).thenReturn(Optional.of(borrada));
        when(imagenRepository.findByPerfumeIdOrderByOrdenAsc(PERFUME_ID))
                .thenReturn(List.of(primera, borrada, tercera));

        service.delete(2L);

        verify(imagenRepository).delete(borrada);
        verify(imageStorage).delete("isabel-perfumes/imagen-2");
        assertTrue(primera.isPrincipal());
        assertFalse(tercera.isPrincipal());
    }

    @Test
    void deleteLastImageLeavesNoPrincipal() {
        Imagen unica = imagen(1L, 0, true);
        when(imagenRepository.findById(1L)).thenReturn(Optional.of(unica));
        when(imagenRepository.findByPerfumeIdOrderByOrdenAsc(PERFUME_ID))
                .thenReturn(List.of(unica));

        service.delete(1L);

        verify(imagenRepository).delete(unica);
        verify(imageStorage).delete("isabel-perfumes/imagen-1");
    }

    @Test
    void deleteMissingImageThrowsNotFound() {
        when(imagenRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(NotFoundException.class, () -> service.delete(99L));
    }

    @Test
    void deletePropagatesStorageFailureAsImageStorageException() {
        Imagen principal = imagen(1L, 0, true);
        when(imagenRepository.findById(1L)).thenReturn(Optional.of(principal));
        when(imagenRepository.findByPerfumeIdOrderByOrdenAsc(PERFUME_ID))
                .thenReturn(List.of(principal));
        doThrow(new ImageStorageException("Cloudinary caído"))
                .when(imageStorage).delete("isabel-perfumes/imagen-1");

        assertThrows(ImageStorageException.class, () -> service.delete(1L));
    }

    @Test
    void reorderAssignsOrderAndMarksProvidedPrincipal() {
        Imagen primera = imagen(1L, 0, true);
        Imagen segunda = imagen(2L, 1, false);
        Imagen tercera = imagen(3L, 2, false);
        stubPerfumeExists();
        when(imagenRepository.findByPerfumeIdOrderByOrdenAsc(PERFUME_ID))
                .thenReturn(List.of(primera, segunda, tercera));

        List<ImagenResponse> responses = service.reorder(PERFUME_ID,
                new ImagenOrdenRequest(List.of(3L, 1L, 2L), 3L));

        assertEquals(List.of(3L, 1L, 2L),
                responses.stream().map(ImagenResponse::id).toList());
        assertEquals(0, responses.get(0).orden());
        assertEquals(1, responses.get(1).orden());
        assertEquals(2, responses.get(2).orden());
        assertTrue(tercera.isPrincipal());
        assertFalse(primera.isPrincipal());
        assertFalse(segunda.isPrincipal());
        verify(imagenRepository).saveAll(List.of(tercera, primera, segunda));
    }

    @Test
    void reorderKeepsCurrentPrincipalWhenNoneProvided() {
        Imagen primera = imagen(1L, 0, true);
        Imagen segunda = imagen(2L, 1, false);
        Imagen tercera = imagen(3L, 2, false);
        stubPerfumeExists();
        when(imagenRepository.findByPerfumeIdOrderByOrdenAsc(PERFUME_ID))
                .thenReturn(List.of(primera, segunda, tercera));

        List<ImagenResponse> responses =
                service.reorder(PERFUME_ID, new ImagenOrdenRequest(List.of(2L, 3L, 1L), null));

        assertEquals(List.of(2L, 3L, 1L),
                responses.stream().map(ImagenResponse::id).toList());
        assertTrue(primera.isPrincipal());
        assertFalse(segunda.isPrincipal());
        assertFalse(tercera.isPrincipal());
    }

    @Test
    void reorderWithUnknownIdThrowsBadRequest() {
        stubPerfumeExists();
        when(imagenRepository.findByPerfumeIdOrderByOrdenAsc(PERFUME_ID))
                .thenReturn(List.of(imagen(1L, 0, true), imagen(2L, 1, false)));

        assertThrows(BadRequestException.class, () -> service.reorder(PERFUME_ID,
                new ImagenOrdenRequest(List.of(1L, 2L, 99L), null)));
    }

    @Test
    void reorderWithDuplicateIdsThrowsBadRequest() {
        stubPerfumeExists();
        when(imagenRepository.findByPerfumeIdOrderByOrdenAsc(PERFUME_ID))
                .thenReturn(List.of(imagen(1L, 0, true), imagen(2L, 1, false)));

        assertThrows(BadRequestException.class, () -> service.reorder(PERFUME_ID,
                new ImagenOrdenRequest(List.of(1L, 1L, 2L), null)));
    }

    @Test
    void reorderWithForeignPrincipalThrowsBadRequest() {
        stubPerfumeExists();
        when(imagenRepository.findByPerfumeIdOrderByOrdenAsc(PERFUME_ID))
                .thenReturn(List.of(imagen(1L, 0, true), imagen(2L, 1, false)));

        assertThrows(BadRequestException.class, () -> service.reorder(PERFUME_ID,
                new ImagenOrdenRequest(List.of(1L, 2L), 99L)));
    }

    @Test
    void reorderOnPerfumeWithoutImagesThrowsBadRequest() {
        stubPerfumeExists();
        when(imagenRepository.findByPerfumeIdOrderByOrdenAsc(PERFUME_ID)).thenReturn(List.of());

        assertThrows(BadRequestException.class, () -> service.reorder(PERFUME_ID,
                new ImagenOrdenRequest(List.of(1L), null)));
    }

    @Test
    void reorderMissingPerfumeThrowsNotFound() {
        when(perfumeRepository.findById(PERFUME_ID)).thenReturn(Optional.empty());

        assertThrows(NotFoundException.class, () -> service.reorder(PERFUME_ID,
                new ImagenOrdenRequest(List.of(1L), null)));
    }

    @Test
    void listReturnsImagesOrdered() {
        stubPerfumeExists();
        when(imagenRepository.findByPerfumeIdOrderByOrdenAsc(PERFUME_ID))
                .thenReturn(List.of(imagen(1L, 0, true), imagen(2L, 1, false)));

        List<ImagenResponse> responses = service.list(PERFUME_ID);

        assertEquals(2, responses.size());
        assertEquals(1L, responses.get(0).id());
        assertTrue(responses.get(0).principal());
        assertEquals(2L, responses.get(1).id());
        assertFalse(responses.get(1).principal());
    }

    @Test
    void listMissingPerfumeThrowsNotFound() {
        when(perfumeRepository.findById(PERFUME_ID)).thenReturn(Optional.empty());

        assertThrows(NotFoundException.class, () -> service.list(PERFUME_ID));
    }

    @Test
    void uploadMissingFilesParameterIsRejectedBeforeAnyWork() {
        stubPerfumeExists();

        assertThrows(BadRequestException.class, () -> service.upload(PERFUME_ID, null));
        verify(imageStorage, never()).upload(any());
        verify(imageStorage, never()).delete(anyString());
    }
}
