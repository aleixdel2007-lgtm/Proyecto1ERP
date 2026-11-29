# LudusERP

ERP de distribución de videojuegos con tienda para el cliente final. Por un lado el panel
interno —catálogo, proveedores, órdenes de compra, claves de licencia, pedidos y facturas,
clientes, empleados y departamentos, más un panel de control que resume los números del
negocio—, y por otro la tienda, donde el cliente compra, recibe su clave, la guarda en su
biblioteca, se descarga el juego y lo valora. Los colaboradores publican sus propios juegos,
que un gestor revisa antes de que salgan al catálogo.

Todo el panel y la tienda están en castellano, inglés y catalán.

## Documentación

La entrega completa está en `docs/Documentació final/`, en PDF:

| Documento | Qué cuenta |
|---|---|
| `GuiaInstalacion` | Requisitos, la clave de cifrado, el arranque y los errores típicos con su solución |
| `ManualUsuario` | Qué ve cada rol y cómo se hace cada cosa, pantalla por pantalla |
| `Arquitectura` | Las capas, las decisiones técnicas con su porqué, y lo que quedó fuera |

El resto de `docs/`: el diseño de clases y de la base de datos en `LudusERP-Disseny-UML.pdf`, los
resúmenes por tema en `resumenes/` —cada uno en PDF y en HTML, los HTML dentro de
`resumenes/html/`— y el prototipo visual del panel en `prototipo.html`.

## Tecnologías

| Pieza | Qué se usa |
|---|---|
| Base | Spring Boot 4.1.1, Java 21 |
| Vistas | Thymeleaf + `thymeleaf-extras-springsecurity6` |
| Datos | MySQL 8.4 con JPA/Hibernate y migraciones Flyway |
| Traducciones | MongoDB 8.0 (`MongoMessageSource`) |
| Seguridad | Spring Security, 7 roles |
| Avisos | WebSocket (STOMP) sobre `/topic` |
| Pago | Stripe |
| Correo | Spring Mail contra Mailpit |
| Tareas | `@Scheduled`: cada 5 minutos cancela los pedidos pendientes de pago que han caducado |
| Facturas | openhtmltopdf |
| Alta masiva | opencsv, para los CSV de empleados y colaboradores |

## Requisitos

- **Java 21**
- **Docker**, encendido antes de arrancar
- **Maven**. El proyecto no trae wrapper (`mvnw`), así que hace falta Maven instalado o
  usar el que viene con NetBeans

## La clave de cifrado

El NIF y el IBAN del empleado, el CIF y el IBAN del proveedor y el código de cada clave de
licencia se guardan cifrados con AES-256-GCM. La clave maestra **no está en el repositorio**:
se lee de la variable de entorno `LUDUSERP_AES_KEY`, y sin ella la aplicación no arranca.

Son 32 bytes en Base64. Para generarla:

```bash
openssl rand -base64 32
```

Dos avisos que ahorran una tarde:

- Todo el grupo necesita **la misma clave** si os pasáis volcados de la base: lo cifrado con
  una no se descifra con otra.
- En Windows, después de crear la variable hay que **reiniciar NetBeans entero**, no solo el
  proyecto, o seguirá sin verla.

## Arrancar

```bash
mvn spring-boot:run
```

No hace falta levantar nada a mano. Spring lee `compose.yaml`, arranca MySQL, MongoDB y
Mailpit, espera a que pasen el healthcheck e inyecta las URL de conexión — por eso en
`application.properties` no hay ni usuario ni contraseña de base de datos.

| Servicio | Dónde |
|---|---|
| Aplicación | http://localhost:8082 |
| Mailpit (correo de prueba) | http://localhost:8025 |
| MySQL | `localhost:3307`, usuario y contraseña `luduserp` |
| MongoDB | `localhost:27018`, usuario y contraseña `luduserp` |

Los puertos de las bases no son los estándar a propósito, para no chocar con un MySQL o un
Mongo que ya tengas instalado. Al cerrar la aplicación los contenedores **siguen encendidos**
(`lifecycle-management=start_only`), así que el siguiente arranque no espera. Para pararlos:
`docker compose stop`.

## Usuarios de prueba

Con el perfil `dev` activo, `config/DatosIniciales` siembra la demo si la base está vacía.
Todos tienen la misma contraseña: **`luduserp`**.

| Correo | Rol |
|---|---|
| `admin@luduserp.cat` | ADMIN |
| `gestor.productos@luduserp.cat` | GESTOR_PRODUCTOS |
| `gestor.clientes@luduserp.cat` | GESTOR_CLIENTES |
| `gestor.inventario@luduserp.cat` | GESTOR_INVENTARIO |
| `ana.torres@example.com` | CLIENTE |
| `jordi.bastida@example.com` | COLABORADOR |

Fuera del perfil `dev` manda `config/DatosAdmin`, que sobre una base sin usuarios crea
únicamente el administrador. Su correo sale de `app.admin.email` y su contraseña de
`app.admin.password`; si esa contraseña no está configurada, la aplicación no arranca, para
que no quede nunca un admin con una contraseña conocida.

## Contraseñas y bloqueo de cuenta

Cada usuario se cambia la contraseña desde su perfil (`POST /user/changePassword`). Hay que
acertar la actual, y la nueva necesita ocho caracteres, una mayúscula, un símbolo y ser
distinta de la vieja. El registro del cliente pide ocho caracteres con mayúscula y número.

**No hay cambio obligatorio en el primer acceso.** La marca `debe_cambiar_password` que lo
preparaba se eliminó el 20/11/2026 —columna, campo, servicios y vistas incluidos— porque
nadie la leía y el cambio desde el perfil cubre el caso.

A los **cinco intentos fallidos** la cuenta se desactiva sola y la aplicación le escribe el
motivo, que el gestor ve al pasar el ratón por el badge INACTIVO del listado de clientes. Un
acierto antes del quinto devuelve el contador a cero. El límite vive en un solo sitio,
`UsuarioServiceImpl.MAX_INTENTOS`, y el texto del motivo lo toma de ahí. Al reactivar la
cuenta se borran el motivo y el contador; al desactivarla a mano, el gestor tiene que
escribir el motivo, que es obligatorio.

## Base de datos y migraciones

El esquema lo construye Flyway desde `src/main/resources/db/migration` (`V1` a `V10`).
Hibernate va con `ddl-auto=validate`: no toca el esquema, solo comprueba que las entidades
cuadren con las tablas y se niega a arrancar si no. Una entidad nueva sin su migración
reventará el arranque, y es queriendo.

Convención del proyecto: cuando hay que cambiar el esquema **se edita la migración que ya
existe**, no se añade una nueva. El esquema se lee de un tirón, pero cambia el checksum de
esa migración, así que cada cambio obliga a recrear la base.

**Si alguien edita una migración ya aplicada**, Flyway se quejará del checksum al siguiente
arranque. La salida buena es recrear la base:

```bash
docker compose down -v
```

Eso borra los volúmenes, así que vuelve a correr todo desde `V1` y se siembra la demo otra
vez. Es también la única forma de ver datos sembrados nuevos: `DatosIniciales` solo escribe
cuando la base está vacía.

## Traducciones

Las claves viven en `src/main/resources/i18n/textos_es|en|ca.properties`, con **el mismo
juego de claves en los tres**. Al arrancar, `TraduccionesIniciales` vuelca a Mongo las que
falten sin pisar las que ya están, y desde ahí las sirve `MongoMessageSource`.

- Después de añadir una clave hay que **reiniciar** para que llegue a Mongo.
- En catalán, si una clave lleva `{0}`, los apóstrofos van **doblados** (`''`), porque
  `MessageFormat` se los come. Sin `{0}` no hace falta.
- Convención: el mensaje de una excepción **es la clave de traducción**, no el texto. El
  controlador la resuelve con `messageSource.getMessage(...)`.
- Estas tres reglas no dependen de que nadie se acuerde: las vigila `TraduccionesTest`, y
  como los tests corren al arrancar, una traducción mal puesta no deja arrancar.

### Qué idioma ve cada usuario

Cada cuenta guarda el suyo en `usuario.idioma_preferencia` (enum `Idioma`, con `ES`, `EN` y `CA`,
por defecto `ES`) y se elige en el bloque **Mis datos** del perfil. Al iniciar sesión, el
`successHandler` de `SecurityConfig` siembra la cookie `idioma` con esa preferencia, así que cada
uno entra en su idioma desde cualquier navegador.

El selector flotante y `?lang=es|en|ca` siguen siendo un cambio **temporal**: mueven la cookie de
la sesión y no tocan la preferencia guardada.

Los correos salen en el idioma **del destinatario**, no en el de quien dispara la acción:
`enviarCuentaActivada` y `enviarAvisoStockBajo` reciben la entidad (`Cliente`, `Empleado`) y leen
su preferencia. La cuenta la activa un gestor que puede estar trabajando en inglés, y el cliente
la recibe en el suyo; el aviso de stock bajo va a todos los gestores de inventario, cada uno en
el que tenga guardado.

**No se elige al registrarse.** Una cuenta nueva empieza en castellano y su dueño la cambia desde
su perfil cuando quiere.

## Alta masiva desde CSV

Los listados de empleados y de colaboradores llevan un botón **Importar CSV** que da de alta
muchas cuentas de una vez. El fichero trae **los mismos datos que pide el formulario de alta**,
contraseña incluida: una fila es un alta, y pasa por el mismo servicio que el formulario, así
que la contraseña acaba cifrada con BCrypt, y el NIF y el IBAN con AES-256-GCM.

El separador es el punto y coma, la codificación UTF-8, y la primera fila tiene que ser
exactamente la de la plantilla, que se descarga desde el propio diálogo. La plantilla baja
**solo con la fila de cabecera** y sin ninguna cuenta de ejemplo, a propósito: una fila de
muestra se importaría tal cual, así que lo único que haría es dar error. Lleva BOM para que
Excel abra bien las tildes, y el importador lo descarta al leer la cabecera.

| Fichero | Columnas |
|---|---|
| Empleados | `email;nombre;apellidos;rol;departamento;cargo;nif;iban;fechaContratacion;idioma;activo;password` |
| Colaboradores | `email;nombre;apellidos;pais;idioma;activo;password` |

- `departamento` va **por nombre**, no por id, y tiene que existir ya en la base.
- `rol` no aparece en el de colaboradores: lo pone la propia entidad al construirse.
- `fechaContratacion` en formato `AAAA-MM-DD`. `idioma` es `ES`, `EN` o `CA`, y vacío queda en
  `ES`. `activo` acepta `true` o `false`, y vacío significa activo.
- `email`, `nombre`, `password` y, en empleados, `rol` y `departamento` son obligatorios. El
  resto de columnas puede ir vacío.
- El tope es de 1000 filas por fichero.

**O entra el fichero completo, o no entra nada.** Primero se revisan todas las filas, y solo si
no hay ni un error se escribe en la base, dentro de una sola transacción. Si algo falla —un
departamento que no existe, un correo ya registrado, un NIF repetido dentro del propio fichero,
una fecha ilegible— la pantalla de informe dice la línea, el campo, el valor que traía y el
motivo, y no se ha creado ninguna cuenta.

Mientras el servidor trabaja, el diálogo enseña una barra de 0 a 100 y deja los botones
inertes, para que nadie piense que la pantalla se ha colgado ni vuelva a darle a Importar. **El
porcentaje es real, no una animación:** el JS se inventa un identificador de proceso y lo manda
en el formulario, el servicio va contando filas en `ProgresoImportacion`, y el diálogo pregunta
cada 400 ms por `/admin/importar/progreso`. El trabajo son dos pasadas —comprobar y crear—, así
que la barra llega a la mitad validando y acaba el resto escribiendo, y el texto de al lado dice
en cuál va.

No se parece a la subida de un juego, donde el porcentaje lo da `xhr.upload.onprogress`: allí lo
que tarda son los megas del ZIP, y aquí el CSV son unos kilobytes que suben al instante, así que
el único que sabe por dónde va es el servidor. El formulario se envía normal, sin XHR; si no hay
JavaScript no viaja el identificador y no hay barra, pero la importación funciona igual.

Las reglas no se duplican en ningún sitio: `EmpleadoServiceImpl` y `ColaboradorServiceImpl`
exponen el mismo `validar...` que usa el formulario, y la importación lo llama fila a fila. Los
motivos del informe tampoco: el mensaje de cada excepción ya es una clave de traducción.

## Tests

```bash
mvn test
```

Son 49 pruebas en siete clases. `AccesoTest`, `ClientesTest`, `PanelControlTest` y
`ImportacionWebTest` levantan solo sus controladores con `@WebMvcTest`; `PanelServiceTest` y
`ImportacionTest` prueban su servicio con Mockito. Ninguna necesita base de datos ni Docker, y
los textos se leen de los `.properties`, así que una clave que falte hace fallar la prueba.

`TraduccionesTest` no levanta Spring: lee los tres `.properties`, las plantillas y el código,
y falla si alguna de estas ocho cosas no cuadra.

| Comprueba | Por qué |
|---|---|
| Las tres listas de claves son idénticas | Un idioma incompleto cae al castellano sin avisar |
| Ninguna clave repetida en un fichero | La segunda gana en silencio |
| Los mismos `{0}`, `{1}`… en los tres idiomas | Un parámetro de menos sale literal en pantalla |
| Apóstrofos doblados en catalán si hay parámetros | `MessageFormat` se los come |
| Toda clave `#{...}` de las plantillas existe | Si no, la página pinta `??clave_es??` |
| Todo literal del Java con prefijo de traducción existe | Caza los mensajes de excepción sin clave |
| Cada valor de `Rol`, `Idioma`, `EstadoClave`, `EstadoCompra`, `EstadoPedido` y `TipoImagen` tiene su clave | Las plantillas las construyen concatenando (`#{'rol.' + ...}`), así que un valor nuevo no da error de compilación |
| Los tres ficheros son UTF-8 válido y sin BOM | Un fichero guardado en otra codificación rompe las tildes, y un BOM se cuela dentro de la primera clave |

Están enganchadas a la fase `process-classes`, de modo que **se ejecutan también al arrancar
la aplicación**: si una se rompe, el arranque se para antes de levantar nada.

## Estructura

```
src/main/java/
  application/   la clase main
  config/        seguridad, WebSocket, cifrado, siembra de datos, tareas programadas, avance de las importaciones
  controller/    un controlador por módulo
  service/       interfaces/ e implement/
  dao/           repositorios de Spring Data (JPA y Mongo)
  model/         entidades, por módulo de negocio
  exception/     excepciones propias, agrupadas por módulo

src/main/resources/
  db/migration/  las migraciones de Flyway
  i18n/          los tres .properties
  templates/     Thymeleaf
  static/        css, js e imágenes

src/test/java/test/  las pruebas y la clase de arranque que necesitan

docs/            diseño UML, documentación final y resúmenes
```

Las clases y las tablas van en castellano; los paquetes, en inglés.

## Archivos subidos

Las imágenes de perfil y de los juegos se guardan en `uploads/`, y los ZIP de los juegos de
colaborador en `juegos-privados/`, fuera de `uploads/` a propósito: todo lo que cuelga de ahí
lo sirve Spring como recurso público, y un ZIP de pago no puede estar al alcance de
cualquiera. Lo entrega un controlador que comprueba antes quién lo pide.

Las dos carpetas están en `.gitignore`, así que no viajan en el repositorio: si recreas la
base, las filas que apuntaban a esos archivos desaparecen y los archivos se quedan huérfanos
en disco.

## Pagos

El pago se hace con Stripe Checkout y la clave secreta sale de la variable
`STRIPE_SECRET_KEY`. Sin ella la aplicación arranca igual, pero al intentar pagar falla. Los
datos de la tarjeta se teclean siempre en Stripe, nunca en un formulario de la aplicación, y
los precios que se cobran salen de nuestra base de datos, no de lo que llegue del navegador.
