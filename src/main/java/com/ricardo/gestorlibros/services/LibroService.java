package com.ricardo.gestorlibros.services;

import com.ricardo.gestorlibros.entities.Libro;
import com.ricardo.gestorlibros.repositories.LibroRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

@Service
public class LibroService {

    @Autowired
    private LibroRepository libroRepository;

    @Autowired
    private StorageService storageService;

    public Page<Libro> findAll(Pageable pageable) {
        return libroRepository.findAll(pageable);
    }

    public Optional<Libro> findById(Long id) {
        return libroRepository.findById(id);
    }

    public Libro create(Libro libro) {
        try {
            return libroRepository.save(libro);
        } catch (DataIntegrityViolationException e) {
            throw new DataIntegrityViolationException("Ya hay un libro con ese título.");
        }
    }

    public Optional<Libro> update(Long id, Libro libroNuevo) {
        return libroRepository.findById(id).map(libro -> {
            libro.setTitulo(libroNuevo.getTitulo());
            libro.setAutor(libroNuevo.getAutor());
            libro.setPrecio(libroNuevo.getPrecio());
            libro.setFechaPublicacion(libroNuevo.getFechaPublicacion());
            return libroRepository.save(libro);
        });
    }

    public boolean delete(Long id) {
        return libroRepository.findById(id).map(libro -> {
            // Borrar la foto del disco si existe
            if (libro.getRutaPortada() != null) {
                storageService.borrar(libro.getRutaPortada());
            }
            libroRepository.delete(libro);
            return true;
        }).orElse(false);
    }

    // Actualiza el campo rutaFoto del empleado (usado por el controlador tras guardar/borrar la foto)
    public Optional<Libro> actualizarFoto(Long id, String rutaFoto) {
        return libroRepository.findById(id).map(libro -> {
            libro.setRutaPortada(rutaFoto);
            return libroRepository.save(libro);
        });
    }

    //metodos para importar y exportar en json -------------------------------------
    public List<Libro> findAllSinPaginacion() {
        return libroRepository.findAll();
    }

    public List<Libro> importarLibros(List<Libro> libros) {
        for (Libro libro : libros) {
            libro.setId(null); // para que JPA genere un id nuevo
        }
        return libroRepository.saveAll(libros);
    }

}
