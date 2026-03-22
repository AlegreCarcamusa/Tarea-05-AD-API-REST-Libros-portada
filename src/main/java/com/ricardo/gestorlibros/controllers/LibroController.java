package com.ricardo.gestorlibros.controllers;

import com.ricardo.gestorlibros.entities.Libro;
import com.ricardo.gestorlibros.services.LibroService;
import com.ricardo.gestorlibros.services.StorageService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.Resource;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.MediaTypeFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.ContentDisposition;
import java.io.InputStream;
import java.util.List;

@CrossOrigin(origins = "*", allowedHeaders = "*")
@RestController
public class LibroController {

    @Autowired
    private LibroService libroService;

    @Autowired
    private StorageService storageService;

    @Autowired
    private ObjectMapper objectMapper;

    @GetMapping("/api/libros")
    public ResponseEntity<Page<Libro>> findAllLibros(@PageableDefault(page = 0, size = 5,
            sort = "titulo", direction = Sort.Direction.ASC) Pageable pageable)
    {
        return ResponseEntity.ok(libroService.findAll(pageable));
    }

    @GetMapping("/api/libros/{id}")
    public ResponseEntity<Libro> findLibro(@PathVariable Long id) {
        return libroService.findById(id)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @PostMapping("/api/libros")
    public ResponseEntity<?> createLibro(@Valid @RequestBody Libro libro) {
        try {
            return ResponseEntity.status(201).body(libroService.create(libro));
        } catch (DataIntegrityViolationException e) {
            return ResponseEntity.badRequest().body("Ya hay un libro con ese título.");
        }
    }

    @PutMapping("/api/libros/{id}")
    public ResponseEntity<Libro> updateLibro(@Valid @RequestBody Libro libroNuevo, @PathVariable Long id) {
        return libroService.update(id, libroNuevo)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @DeleteMapping("/api/libros/{id}")
    public ResponseEntity<Object> deleteLibro(@PathVariable Long id) {
        if (libroService.delete(id)) {
            return ResponseEntity.noContent().build();
        }
        return ResponseEntity.notFound().build();
    }

    // POST /api/libros/{id}/portada----------------------------------------------------------------------------------
    @PostMapping("/api/libros/{id}/portada")
    public ResponseEntity<Libro> subirFoto(
            @PathVariable Long id,
            @RequestParam("file") MultipartFile foto) {
        return libroService.findById(id).map(libro -> {
            // Si ya tenía foto, borrar la anterior del disco
            if (libro.getRutaPortada() != null) {
                storageService.borrar(libro.getRutaPortada());
            }
            String nombreGuardado = storageService.guardar(foto);
            // Actualizamos el nombre del fichero en la BD
            return ResponseEntity.ok(libroService.actualizarFoto(id, nombreGuardado).get());
        }).orElseGet(() -> ResponseEntity.notFound().build());
    }

    // GET /api/libros/{id}/por
    @GetMapping("/api/libros/{id}/portada")
    public ResponseEntity<Resource> getFoto(@PathVariable Long id) {
        return libroService.findById(id)
                .filter(l -> l.getRutaPortada() != null)
                .map(l -> {
                    Resource recurso = storageService.cargar(l.getRutaPortada());
                    // Detectamos el MediaType a partir del nombre del fichero
                    MediaType mediaType = MediaTypeFactory.getMediaType(recurso)
                            .orElse(MediaType.APPLICATION_OCTET_STREAM);
                    return ResponseEntity.ok()
                            .header(HttpHeaders.CONTENT_DISPOSITION,
                                    "inline; filename=\"" + recurso.getFilename() + "\"")
                            .contentType(mediaType)
                            .body(recurso);
                })
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    // DELETE /api/libros/{id}/portada
    @DeleteMapping("/api/libros/{id}/portada")
    public ResponseEntity<Void> deleteFoto(@PathVariable Long id) {
        return libroService.findById(id)
                .filter(l -> l.getRutaPortada() != null)
                .map(l -> {
                    storageService.borrar(l.getRutaPortada());
                    libroService.actualizarFoto(id, null);
                    return ResponseEntity.noContent().<Void>build();
                })
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    //importar y exportar json-------------------------------------------------------------------------------------
    @GetMapping("/api/libros/export/json")
    public ResponseEntity<?> exportarJson() {
        try {
            List<Libro> libros = libroService.findAllSinPaginacion();

            byte[] jsonBytes = objectMapper.writerWithDefaultPrettyPrinter()
                    .writeValueAsBytes(libros);

            return ResponseEntity.ok()
                    .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"catalogo-libros.json\"")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(jsonBytes);

        } catch (Exception e) {
            e.printStackTrace();
            return ResponseEntity.internalServerError().body("Error al exportar JSON: " + e.getMessage());
        }
    }

    @PostMapping("/api/libros/import/json")
    public ResponseEntity<?> importarJson(@RequestParam("file") MultipartFile fichero) {
        try {
            if (fichero.isEmpty()) {
                return ResponseEntity.badRequest().body("Debes subir un fichero JSON");
            }

            List<Libro> libros;
            try (InputStream inputStream = fichero.getInputStream()) {
                libros = objectMapper.readValue(inputStream, new TypeReference<List<Libro>>() {});
            }

            List<Libro> librosGuardados = libroService.importarLibros(libros);

            return ResponseEntity.ok(librosGuardados);

        } catch (DataIntegrityViolationException e) {
            return ResponseEntity.badRequest().body("Hay libros repetidos por título en el JSON o en la base de datos.");
        } catch (Exception e) {
            return ResponseEntity.badRequest().body("Error al importar el fichero JSON");
        }
    }


}
