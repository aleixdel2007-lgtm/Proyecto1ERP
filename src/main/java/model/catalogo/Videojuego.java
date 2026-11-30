package model.catalogo;

import config.PegiConverter;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import model.aprovisionamiento.Proveedor;
import model.seguridad.Colaborador;
import org.springframework.format.annotation.DateTimeFormat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Entity
@Table(name = "videojuego")
@Getter
@Setter
public class Videojuego {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "titulo", nullable = false, length = 150)
    private String titulo;

    @Column(name = "sinopsis", columnDefinition = "TEXT")
    private String sinopsis;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "proveedor_id")
    private Proveedor proveedor;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "colaborador_id")
    private Colaborador colaborador;

    @Column(name = "precio", nullable = false, precision = 10, scale = 2)
    private BigDecimal precio;

    @Column(name = "precio_descuento", precision = 10, scale = 2)
    private BigDecimal precioDescuento;

    @Column(name = "fecha_lanzamiento")
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate fechaLanzamiento;

    @Column(name = "pegi", nullable = false)
    @Convert(converter = PegiConverter.class)
    private Pegi pegi;

    @Column(name = "activo", nullable = false)
    private boolean activo = true;

    // Cuando se publico por primera vez. Nula significa que nunca ha estado en la tienda
    @Column(name = "fecha_publicacion")
    private LocalDateTime fechaPublicacion;

    @Column(name = "pendiente_revision", nullable = false)
    private boolean pendienteRevision = false;

    @Column(name = "stock_ilimitado", nullable = false)
    private boolean stockIlimitado = false;

    @Column(name = "umbral_stock_bajo", nullable = false)
    private int umbralStockBajo = 10;

    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(name = "videojuego_categoria",
            joinColumns = @JoinColumn(name = "videojuego_id"),
            inverseJoinColumns = @JoinColumn(name = "categoria_id"))
    private Set<Categoria> categorias = new HashSet<>();

    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(name = "videojuego_plataforma",
            joinColumns = @JoinColumn(name = "videojuego_id"),
            inverseJoinColumns = @JoinColumn(name = "plataforma_id"))
    private Set<Plataforma> plataformas = new HashSet<>();

    @OneToMany(mappedBy = "videojuego", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("orden, id")
    private List<ImagenVideojuego> imagenes = new ArrayList<>();

}
