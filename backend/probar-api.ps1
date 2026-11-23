# Pruebas rapidas de la API. Ejecutar en una SEGUNDA ventana de PowerShell,
# dejando el backend corriendo en la primera.
#
#   cd C:\proyectos\web-saass\retail-comercial-suite-integrada-web-saas\backend
#   .\probar-api.ps1

$base = "http://localhost:9080"
$fallos = 0

function Detalle($err) {
    try {
        $flujo = $err.Exception.Response.GetResponseStream()
        $texto = (New-Object System.IO.StreamReader($flujo)).ReadToEnd()
        $json  = $texto | ConvertFrom-Json
        if ($json.referencia) { return "$($json.title): $($json.detail)" }
        return $json.detail
    } catch { return $err.Exception.Message }
}

function Ok($texto)    { Write-Host "  OK    $texto" -ForegroundColor Green }
function Falla($texto) { Write-Host "  FALLA $texto" -ForegroundColor Red; $script:fallos++ }

Write-Host "`n[1] Login con credenciales validas" -ForegroundColor Cyan
try {
    $login = Invoke-RestMethod -Uri "$base/api/auth/login" -Method Post `
        -ContentType "application/json" `
        -Body '{"email":"admin@miminimarket.pe","password":"admin123"}'
    Ok "token recibido, vigencia $($login.expiraEnSegundos)s"
    Ok "usuario: $($login.usuario.nombre) / rol $($login.usuario.rol)"
    Ok "empresa: $($login.usuario.empresa.razonSocial) ($($login.usuario.empresa.simboloMoneda), IGV $($login.usuario.empresa.igv)%)"
} catch {
    Falla "el login no devolvio 200: $($_.Exception.Message)"
    Write-Host "`nSin token no se puede seguir. Revisa la consola del backend." -ForegroundColor Yellow
    exit 1
}

Write-Host "`n[2] El contexto de empresa llega hasta PostgreSQL" -ForegroundColor Cyan
$cabeceras = @{ Authorization = "Bearer " + $login.token }
$diag = Invoke-RestMethod -Uri "$base/api/diagnostico/tenant" -Headers $cabeceras
$diag | Format-List
if ($diag.empresaEnContexto -eq $diag.empresaEnBaseDeDatos -and $diag.empresaEnBaseDeDatos -ne "") {
    Ok "empresaEnContexto y empresaEnBaseDeDatos coinciden ($($diag.empresaEnBaseDeDatos))"
} else {
    Falla "no coinciden: contexto=$($diag.empresaEnContexto) base=$($diag.empresaEnBaseDeDatos)"
}

Write-Host "`n[3] Sin token debe rechazar" -ForegroundColor Cyan
try {
    Invoke-RestMethod -Uri "$base/api/diagnostico/tenant" | Out-Null
    Falla "respondio sin autenticacion"
} catch {
    $codigo = $_.Exception.Response.StatusCode.value__
    if ($codigo -eq 401) { Ok "401 como se esperaba" } else { Falla "devolvio $codigo en vez de 401" }
}

Write-Host "`n[4] Contrasena incorrecta debe rechazar" -ForegroundColor Cyan
try {
    Invoke-RestMethod -Uri "$base/api/auth/login" -Method Post -ContentType "application/json" `
        -Body '{"email":"admin@miminimarket.pe","password":"estanoes"}' | Out-Null
    Falla "acepto una contrasena incorrecta"
} catch {
    $codigo = $_.Exception.Response.StatusCode.value__
    if ($codigo -eq 401) { Ok "401 como se esperaba" } else { Falla "devolvio $codigo en vez de 401" }
}


# =============================================================================
#  Modulo de Productos y menu  (anadido tras la Fase 1)
# =============================================================================

Write-Host "`n[5] Menu del administrador" -ForegroundColor Cyan
$menu = Invoke-RestMethod -Uri "$base/api/me/menu" -Headers $cabeceras
$total = ($menu.grupos | ForEach-Object { $_.modulos.Count } | Measure-Object -Sum).Sum
if ($total -gt 10) { Ok "$total modulos en $($menu.grupos.Count) grupos" }
else { Falla "solo $total modulos; se esperaban mas de 10" }
$menu.grupos | ForEach-Object {
    Write-Host ("        {0}: {1}" -f $_.nombre, (($_.modulos | ForEach-Object { $_.slug }) -join ', '))
}

Write-Host "`n[6] Listado de productos" -ForegroundColor Cyan
try { $lista = Invoke-RestMethod -Uri "$base/api/productos?tamano=5" -Headers $cabeceras }
catch { Falla (Detalle $_); $lista = $null }
if ($lista -and $lista.totalElements -eq 15) { Ok "15 productos en total, $($lista.content.Count) en esta pagina" }
else { Falla "se esperaban 15 productos y llegaron $($lista.totalElements)" }
$lista.content | ForEach-Object {
    Write-Host ("        {0,-6} {1,-30} stock {2,8}  {3}" -f $_.codigo, $_.nombre, $_.stock, $(if($_.bajoMinimo){"BAJO MINIMO"}else{""}))
}

Write-Host "`n[7] Busqueda sin tildes: 'azucar' debe encontrar 'Azucar'" -ForegroundColor Cyan
try { $busq = Invoke-RestMethod -Uri "$base/api/productos?texto=azucar" -Headers $cabeceras }
catch { Falla (Detalle $_); $busq = $null }
if ($busq -and $busq.totalElements -ge 1) { Ok "encontro: $($busq.content[0].nombre)" }
else { Falla "no encontro nada" }

Write-Host "`n[8] Crear un producto" -ForegroundColor Cyan
$codigo = "TEST" + (Get-Random -Maximum 9999)
$cuerpo = @{ codigo=$codigo; nombre="Producto de prueba"; precioCompra=1.50
             precioVenta=2.50; stockMinimo=5; tipoAfectacionIgv="10" } | ConvertTo-Json
try {
    $creado = Invoke-RestMethod -Uri "$base/api/productos" -Method Post -Headers $cabeceras `
                                -ContentType "application/json" -Body $cuerpo
    Ok "creado con id $($creado.id), codigo $($creado.codigo)"
    $nuevoId = $creado.id
} catch { Falla "no se pudo crear: $($_.Exception.Message)"; $nuevoId = $null }

Write-Host "`n[9] Codigo duplicado debe rechazarse" -ForegroundColor Cyan
try {
    Invoke-RestMethod -Uri "$base/api/productos" -Method Post -Headers $cabeceras `
                      -ContentType "application/json" -Body $cuerpo | Out-Null
    Falla "acepto un codigo duplicado"
} catch {
    # 422 Unprocessable Entity: la peticion esta bien formada pero viola una
    # regla de negocio. Es lo que devuelve GlobalExceptionHandler y es correcto.
    if ($_.Exception.Response.StatusCode.value__ -eq 422) { Ok "422 como se esperaba" }
    else { Falla "devolvio $($_.Exception.Response.StatusCode.value__) en vez de 422" }
}

Write-Host "`n[10] Datos invalidos deben rechazarse" -ForegroundColor Cyan
$malo = @{ codigo=""; nombre=""; precioCompra=-5; precioVenta=1
           stockMinimo=0; tipoAfectacionIgv="99" } | ConvertTo-Json
try {
    Invoke-RestMethod -Uri "$base/api/productos" -Method Post -Headers $cabeceras `
                      -ContentType "application/json" -Body $malo | Out-Null
    Falla "acepto datos invalidos"
} catch {
    if ($_.Exception.Response.StatusCode.value__ -eq 400) { Ok "400 con los errores de validacion" }
    else { Falla "devolvio $($_.Exception.Response.StatusCode.value__) en vez de 400" }
}

Write-Host "`n[11] El cajero NO debe poder ver productos" -ForegroundColor Cyan
$loginCajero = Invoke-RestMethod -Uri "$base/api/auth/login" -Method Post `
    -ContentType "application/json" `
    -Body '{"email":"cajero@miminimarket.pe","password":"admin123"}'
$cabCajero = @{ Authorization = "Bearer " + $loginCajero.token }
try {
    Invoke-RestMethod -Uri "$base/api/productos" -Headers $cabCajero | Out-Null
    Falla "el cajero pudo listar productos"
} catch {
    if ($_.Exception.Response.StatusCode.value__ -eq 403) { Ok "403: su rol no tiene ese permiso" }
    else { Falla "devolvio $($_.Exception.Response.StatusCode.value__) en vez de 403" }
}

Write-Host "`n[12] Dar de baja el producto de prueba" -ForegroundColor Cyan
if ($nuevoId) {
    Invoke-RestMethod -Uri "$base/api/productos/$nuevoId" -Method Delete -Headers $cabeceras | Out-Null
    try { $tras = Invoke-RestMethod -Uri "$base/api/productos?texto=$codigo" -Headers $cabeceras }
    catch { Falla (Detalle $_); $tras = $null }
    if ($tras -and $tras.totalElements -eq 0) { Ok "baja logica correcta: ya no aparece en el listado" }
    else { Falla "sigue apareciendo tras darlo de baja" }
} else { Falla "no hay producto que dar de baja" }

Write-Host "`n[13] Filtro de reposicion: solo los que estan bajo minimo" -ForegroundColor Cyan
try {
    $bajo = Invoke-RestMethod -Uri "$base/api/productos?bajoMinimo=true" -Headers $cabeceras
    if ($bajo.totalElements -eq 4) {
        Ok "4 productos por reponer"
        $bajo.content | ForEach-Object {
            Write-Host ("        {0,-6} {1,-30} stock {2}" -f $_.codigo, $_.nombre, $_.stock)
        }
    } else { Falla "se esperaban 4 y llegaron $($bajo.totalElements)" }
} catch { Falla (Detalle $_) }

Write-Host ""
if ($fallos -eq 0) { Write-Host "TODO EN VERDE" -ForegroundColor Green }
else { Write-Host "$fallos comprobacion(es) fallaron" -ForegroundColor Red }
