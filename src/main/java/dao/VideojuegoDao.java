package dao;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import model.catalogo.Pegi;
import model.catalogo.Videojuego;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface VideojuegoDao extends JpaRepository<Videojuego, Long> {

    /*
     * El listado del CRUD del panel: devuelve los videojuegos que encajan con los filtros,
     * saltandose cada uno que llegue a null. A diferencia del de la tienda, este NO esconde
     * los juegos retirados: el gestor tiene que poder verlos y volver a publicarlos, y por eso
     * activo es un parametro de tres estados y no una condicion fija.
     *
     * soloColaborador parte el listado en los dos apartados de la pantalla: null son todos,
     * true solo los que ha subido un colaborador y false solo los nuestros, los que vienen de
     * un proveedor.
     *
     * Las dos N:M se unen SIN fetch para que el filtro no duplique filas; las colecciones las
     * trae despues listarConClasificacion.
     */
    @Query("select distinct v from Videojuego v "
            + "left join fetch v.proveedor "
            + "left join fetch v.colaborador "
            + "left join v.categorias c "
            + "left join v.plataformas p "
            + "where (:texto is null or lower(v.titulo) like lower(concat(:texto, '%'))) "
            + "and (:categoriaId is null or c.id = :categoriaId) "
            + "and (:plataformaId is null or p.id = :plataformaId) "
            + "and (:precioMin is null or v.precio >= :precioMin) "
            + "and (:precioMax is null or v.precio <= :precioMax) "
            + "and (:activo is null or v.activo = :activo) "
            + "and (:proveedorId is null or v.proveedor.id = :proveedorId) "
            + "and (:soloColaborador is null "
            + "     or (:soloColaborador = true and v.colaborador is not null) "
            + "     or (:soloColaborador = false and v.colaborador is null)) "
            + "order by v.titulo")
    List<Videojuego> listarFiltrado(@Param("texto") String texto,
            @Param("categoriaId") Long categoriaId,
            @Param("plataformaId") Long plataformaId,
            @Param("precioMin") BigDecimal precioMin,
            @Param("precioMax") BigDecimal precioMax,
            @Param("activo") Boolean activo,
            @Param("proveedorId") Long proveedorId,
            @Param("soloColaborador") Boolean soloColaborador);

    @Query("select distinct v from Videojuego v "
            + "left join fetch v.proveedor "
            + "left join fetch v.colaborador "
            + "left join fetch v.categorias "
            + "left join fetch v.plataformas "
            + "where v.id in :ids "
            + "order by v.titulo")
    List<Videojuego> listarConClasificacion(@Param("ids") List<Long> ids);

    @Query("select distinct v from Videojuego v "
            + "left join fetch v.proveedor "
            + "left join fetch v.colaborador "
            + "left join fetch v.categorias "
            + "left join fetch v.plataformas "
            + "where v.id = :id")
    Optional<Videojuego> buscarConDetalle(@Param("id") Long id);

    @Query("select distinct v from Videojuego v "
            + "left join fetch v.categorias "
            + "left join fetch v.plataformas "
            + "where v.colaborador.email = :email "
            + "order by v.titulo")
    List<Videojuego> listarDeColaborador(@Param("email") String email);

    long countByColaboradorId(Long colaboradorId);

    @Query("select v.colaborador.id, count(v) from Videojuego v "
            + "where v.colaborador is not null "
            + "group by v.colaborador.id")
    List<Object[]> contarPorColaborador();

    long countByCategoriasId(Long categoriaId);

    @Query("select c.id, count(v) from Videojuego v "
            + "join v.categorias c "
            + "group by c.id")
    List<Object[]> contarPorCategoria();

    long countByPlataformasId(Long plataformaId);

    @Query("select p.id, count(v) from Videojuego v "
            + "join v.plataformas p "
            + "group by p.id")
    List<Object[]> contarPorPlataforma();

    @Query("select distinct v from Videojuego v "
            + "left join fetch v.proveedor "
            + "left join fetch v.colaborador "
            + "left join v.categorias c "
            + "left join v.plataformas p "
            + "where v.activo = true "
            + "and v.colaborador is null "
            + "and (:texto is null or lower(v.titulo) like lower(concat('%', :texto, '%'))) "
            + "and (:categoriaId is null or c.id = :categoriaId) "
            + "and (:plataformaId is null or p.id = :plataformaId) "
            + "and (:precioMin is null or coalesce(v.precioDescuento, v.precio) >= :precioMin) "
            + "and (:precioMax is null or coalesce(v.precioDescuento, v.precio) <= :precioMax) "
            + "and (:pegi is null or v.pegi = :pegi) "
            + "order by v.titulo")
    List<Videojuego> listarCatalogoTienda(@Param("texto") String texto,
            @Param("categoriaId") Long categoriaId,
            @Param("plataformaId") Long plataformaId,
            @Param("precioMin") BigDecimal precioMin,
            @Param("precioMax") BigDecimal precioMax,
            @Param("pegi") Pegi pegi);

    @Query("select distinct v from Videojuego v "
            + "left join fetch v.proveedor "
            + "left join fetch v.colaborador "
            + "left join v.categorias c "
            + "left join v.plataformas p "
            + "where v.activo = true "
            + "and v.colaborador is null "
            + "and v.precioDescuento is not null "
            + "and (:texto is null or lower(v.titulo) like lower(concat('%', :texto, '%'))) "
            + "and (:categoriaId is null or c.id = :categoriaId) "
            + "and (:plataformaId is null or p.id = :plataformaId) "
            + "and (:precioMin is null or coalesce(v.precioDescuento, v.precio) >= :precioMin) "
            + "and (:precioMax is null or coalesce(v.precioDescuento, v.precio) <= :precioMax) "
            + "and (:pegi is null or v.pegi = :pegi) "
            + "order by v.titulo")
    List<Videojuego> listarOfertasTienda(@Param("texto") String texto,
            @Param("categoriaId") Long categoriaId,
            @Param("plataformaId") Long plataformaId,
            @Param("precioMin") BigDecimal precioMin,
            @Param("precioMax") BigDecimal precioMax,
            @Param("pegi") Pegi pegi);

    @Query("select distinct v from Videojuego v "
            + "left join fetch v.proveedor "
            + "left join fetch v.colaborador "
            + "left join v.categorias c "
            + "left join v.plataformas p "
            + "where v.activo = true "
            + "and v.colaborador is not null "
            + "and (:texto is null or lower(v.titulo) like lower(concat('%', :texto, '%'))) "
            + "and (:categoriaId is null or c.id = :categoriaId) "
            + "and (:plataformaId is null or p.id = :plataformaId) "
            + "and (:precioMin is null or coalesce(v.precioDescuento, v.precio) >= :precioMin) "
            + "and (:precioMax is null or coalesce(v.precioDescuento, v.precio) <= :precioMax) "
            + "and (:pegi is null or v.pegi = :pegi) "
            + "order by v.titulo")
    List<Videojuego> listarColaboracionesTienda(@Param("texto") String texto,
            @Param("categoriaId") Long categoriaId,
            @Param("plataformaId") Long plataformaId,
            @Param("precioMin") BigDecimal precioMin,
            @Param("precioMax") BigDecimal precioMax,
            @Param("pegi") Pegi pegi);

    /*
     * La ficha que abre un cliente, con el proveedor, el colaborador y las dos N:M cargados.
     * No se usa buscarConDetalle porque esa no mira el activo, y un cliente que escriba el id
     * de un juego retirado en la URL veria su ficha. Al no encontrarlo devuelve el Optional
     * vacio y el servicio lanza VideojuegoNoEncontradoException, que ya responde un 404
     */
    @Query("select distinct v from Videojuego v "
            + "left join fetch v.proveedor "
            + "left join fetch v.colaborador "
            + "left join fetch v.categorias "
            + "left join fetch v.plataformas "
            + "where v.id = :id and v.activo = true")
    Optional<Videojuego> buscarActivoConDetalle(@Param("id") Long id);

    // Cuenta los juegos de colaboradores que esperan a que el gestor de productos los revise
    @Query("select count(v) from Videojuego v where v.pendienteRevision = true")
    long contarPendientesRevision();
    
}
