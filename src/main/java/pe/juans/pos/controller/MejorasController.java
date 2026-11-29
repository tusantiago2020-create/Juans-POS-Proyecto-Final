package pe.juans.pos.controller;
import pe.juans.pos.repository.*;
import pe.juans.pos.model.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.transaction.annotation.Transactional;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.URI;
import java.net.http.*;
import java.time.*;
import java.util.*;
@RestController @RequestMapping("/api")
public class MejorasController {
 private final ProductoRepository productos; private final MovimientoInventarioRepository movimientos;
 private final ObjectMapper json; private final String token;
 public MejorasController(ProductoRepository p, MovimientoInventarioRepository m, ObjectMapper j,@Value("${juans.sunat.token:}") String t){productos=p;movimientos=m;json=j;token=t.strip();}
 @PostMapping("/clientes/consulta-ruc") @PreAuthorize("hasRole('ADMIN')")
 public Map<String,String> consultar(@RequestBody Map<String,String> solicitud){
  String ruc=solicitud.getOrDefault("ruc", "");
  if(!ruc.matches("[0-9]{11}"))throw new IllegalArgumentException("Ingresa un RUC de 11 dígitos");
  if(token.isBlank())throw new IllegalStateException("Consulta SUNAT no configurada. Registra los datos manualmente.");
  try {
   var req=HttpRequest.newBuilder(URI.create("https://api.decolecta.com/v1/sunat/ruc?numero="+ruc)).timeout(Duration.ofSeconds(10)).header("Authorization","Bearer "+token).header("Accept","application/json").GET().build();
   var res=HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build().send(req,HttpResponse.BodyHandlers.ofString());
   if(res.statusCode()==404)throw new IllegalArgumentException("RUC no encontrado");
   if(res.statusCode()!=200)throw new IllegalStateException("Servicio de consulta no disponible. Puedes registrar manualmente.");
   var n=json.readTree(res.body()); String nombre=n.path("razon_social").asText(n.path("razonSocial").asText(""));
   if(nombre.isBlank())throw new IllegalStateException("El proveedor no devolvió una razón social válida");
   return Map.of("documento",ruc,"nombres",nombre,"estado",n.path("estado").asText(""),"condicion",n.path("condicion").asText(""));
  }catch(java.io.IOException e){throw new IllegalStateException("No se pudo conectar al servicio SUNAT");}
  catch(InterruptedException e){Thread.currentThread().interrupt();throw new IllegalStateException("Consulta interrumpida");}
 }
 // El administrador consulta únicamente para registrar al cliente autorizado.
 @PostMapping("/clientes/consulta-dni") @PreAuthorize("hasRole('ADMIN')")
 public Map<String,String> consultarDni(@RequestBody Map<String,Object> solicitud){
  Object documento=solicitud.get("dni");
  if(!(documento instanceof String dni)||!dni.matches("[0-9]{8}"))
   throw new IllegalArgumentException("Ingresa un DNI de 8 dígitos");
  if(!Boolean.TRUE.equals(solicitud.get("autorizado")))
   throw new IllegalArgumentException("Confirma la autorización del cliente antes de consultar su DNI");
  if(token.isBlank())throw new IllegalStateException("Consulta DNI no configurada. Puedes registrar manualmente.");
  try {
   var req=HttpRequest.newBuilder(URI.create("https://api.decolecta.com/v1/reniec/dni?numero="+dni))
    .timeout(Duration.ofSeconds(10)).header("Authorization","Bearer "+token).header("Accept","application/json").GET().build();
   var res=HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build().send(req,HttpResponse.BodyHandlers.ofString());
   switch(res.statusCode()){
    case 200: break;
    case 400,404: throw new IllegalArgumentException("DNI no encontrado o no aceptado por el proveedor");
    case 401,403: throw new IllegalStateException("Acceso a consulta DNI no autorizado. Revisa el token y sus permisos.");
    case 429: throw new IllegalStateException("Límite de consultas alcanzado. Puedes registrar manualmente.");
    default: throw new IllegalStateException("Servicio de consulta DNI no disponible. Puedes registrar manualmente.");
   }
   return datosDni(dni,json.readTree(res.body()));
  }catch(java.io.IOException e){throw new IllegalStateException("No se pudo conectar o leer la respuesta del servicio DNI");}
  catch(InterruptedException e){Thread.currentThread().interrupt();throw new IllegalStateException("Consulta interrumpida");}
 }
 static Map<String,String> datosDni(String dni,com.fasterxml.jackson.databind.JsonNode n){
  if(n==null||!dni.equals(n.path("document_number").asText("")))
   throw new IllegalStateException("El proveedor no confirmó el DNI consultado");
  String nombre=n.path("full_name").asText("").strip();
  if(nombre.isBlank())nombre=String.join(" ",n.path("first_name").asText(""),n.path("first_last_name").asText(""),n.path("second_last_name").asText("")).strip().replaceAll(" +"," ");
  if(nombre.isBlank())throw new IllegalStateException("El proveedor no devolvió nombres válidos");
  return Map.of("documento",dni,"nombres",nombre);
 }
 public record Fila(Long id,LocalDateTime fecha,String tipo,String motivo,int entrada,int salida,long saldo){}
 public record Kardex(long inicial,long entradas,long salidas,long saldo,int stockActual,long baseHistorica,List<Fila> filas){}
 @GetMapping("/kardex/productos") public List<Producto> catalogo(){return productos.findAll();}
 @GetMapping("/kardex/{id}") @Transactional
 public Kardex kardex(@PathVariable Long id,@RequestParam(required=false) @org.springframework.format.annotation.DateTimeFormat(iso=org.springframework.format.annotation.DateTimeFormat.ISO.DATE) LocalDate desde,@RequestParam(required=false) @org.springframework.format.annotation.DateTimeFormat(iso=org.springframework.format.annotation.DateTimeFormat.ISO.DATE) LocalDate hasta){
  if(desde!=null&&hasta!=null&&desde.isAfter(hasta))throw new IllegalArgumentException("Rango de fechas inválido");
  var p=productos.bloquearPorId(id).orElseThrow(()->new IllegalArgumentException("Producto no existe"));
  var ms=movimientos.findByIdProductoOrderByFechaHoraAscIdAsc(id);
  long base=p.stockActual-ms.stream().mapToLong(m->m.cantidad).sum(), saldo=base, inicial=base, entradas=0,salidas=0;
  List<Fila> filas=new ArrayList<>();
  for(var m:ms){var dia=m.fechaHora.toLocalDate(); if(hasta!=null&&dia.isAfter(hasta))break;
   saldo+=m.cantidad; if(desde!=null&&dia.isBefore(desde)){inicial=saldo;continue;}
   int ent=Math.max(0,m.cantidad),sal=Math.max(0,-m.cantidad);entradas+=ent;salidas+=sal;
   filas.add(new Fila(m.id,m.fechaHora,m.tipo,m.motivo,ent,sal,saldo));}
  return new Kardex(inicial,entradas,salidas,saldo,p.stockActual,base,filas);
 }
}
