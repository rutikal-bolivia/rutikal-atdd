<?php
require '/var/www/html/vendor/autoload.php';
$app = require '/var/www/html/bootstrap/app.php';
$app->make(Illuminate\Contracts\Console\Kernel::class)->bootstrap();

use Illuminate\Support\Facades\DB;
use Illuminate\Support\Facades\Hash;

if (config('database.connections.mysql.host') !== 'db') {
    throw new RuntimeException('Se requiere el MySQL del proyecto local.');
}
$cleanup = getenv('RUTIKAL_FIXTURE_CLEANUP');
if ($cleanup !== false) {
    if (!preg_match('/^[0-9a-f]{8}$/D', $cleanup)) {
        throw new RuntimeException('Identificador de datos QA inválido.');
    }
    DB::transaction(function () use ($cleanup) {
        $ruta = DB::table('rutas')->where('nombre', "Ruta QA Diego $cleanup")->value('id');
        if ($ruta !== null) {
            $semilla = strtoupper(substr($cleanup, 0, 5));
            DB::table('vehiculos')->where('ruta_id', $ruta)->whereIn('codigo', [
                "DQA-A-$semilla", "DQA-B-$semilla", "ATDD-A-$cleanup", "ATDD-B-$cleanup",
            ])->delete();
            DB::table('rutas')->where('id', $ruta)->delete();
        }
        $noticias = ["Noticia QA posterior $cleanup", "Noticia QA Diego $cleanup"];
        for ($i = 1; $i < 50; $i++) {
            $noticias[] = "Noticia QA lote $cleanup $i";
        }
        DB::table('noticias')->whereIn('titulo', $noticias)->delete();
        DB::table('alertas')->whereIn('titulo', [
            "Aviso QA vigente $cleanup", "Aviso QA finalizado $cleanup",
        ])->delete();
        $usuarios = DB::table('usuarios')->whereIn('correo', [
            "admin-qa-$cleanup@rutikal.example", "org-qa-$cleanup@rutikal.example",
            "conductor-a-$cleanup@rutikal.example", "conductor-b-$cleanup@rutikal.example",
        ])->pluck('id');
        $estado = getenv('RUTIKAL_FIXTURE_PUBLIC_STATE');
        if ($estado !== false) {
            $anterior = json_decode(base64_decode($estado, true), true, flags: JSON_THROW_ON_ERROR);
            DB::table('rutas')->where('id', $anterior['id'])
                ->where('nombre', 'like', 'Ruta QA Diego %')
                ->whereIn('updated_by', $usuarios)
                ->update([
                    'activo' => $anterior['activo'], 'color' => $anterior['color'],
                    'updated_by' => $anterior['updated_by'], 'updated_at' => $anterior['updated_at'],
                ]);
        }
        DB::table('conductores')->whereIn('usuario_id', $usuarios)->delete();
        DB::table('personal_access_tokens')->where('tokenable_type', App\Models\User::class)
            ->whereIn('tokenable_id', $usuarios)->delete();
        DB::table('usuarios')->whereIn('id', $usuarios)->delete();
        DB::table('organizaciones')->whereIn('nombre', [
            "QA Diego A $cleanup", "QA Diego B $cleanup",
        ])->delete();
    });
    exit;
}

$fixture = DB::transaction(function () {
    $suffix = bin2hex(random_bytes(4));
    $now = now();
    $stamps = ['created_at' => $now, 'updated_at' => $now];
    $password = 'QA-' . bin2hex(random_bytes(16)) . '!';
    $role = fn ($name) => DB::table('roles')->where('nombre', $name)->value('id');
    $user = function ($email, $name, $roleName, $org) use ($password, $stamps, $role, $now) {
        return DB::table('usuarios')->insertGetId($stamps + [
            'nombre' => $name, 'apellido' => 'Sintético', 'correo' => $email,
            'contrasenia' => Hash::make($password), 'rol_id' => $role($roleName),
            'organizacion_id' => $org, 'active' => true, 'email_verified_at' => $now,
        ]);
    };
    $orgA = DB::table('organizaciones')->insertGetId($stamps + ['nombre' => "QA Diego A $suffix"]);
    $orgB = DB::table('organizaciones')->insertGetId($stamps + ['nombre' => "QA Diego B $suffix"]);
    $adminEmail = "admin-qa-$suffix@rutikal.example";
    $orgEmail = "org-qa-$suffix@rutikal.example";
    $nameA = "Conductor QA A $suffix";
    $nameB = "Conductor QA B $suffix";
    $admin = $user($adminEmail, 'Administrador QA', 'administrador', null);
    $user($orgEmail, 'Administrador QA A', 'admin_organizacion', $orgA);
    foreach ([[$orgA, $nameA, 'a'], [$orgB, $nameB, 'b']] as [$org, $name, $key]) {
        $driver = $user("conductor-$key-$suffix@rutikal.example", $name, 'conductor', $org);
        DB::table('conductores')->insert($stamps + [
            'usuario_id' => $driver, 'organizacion_id' => $org,
            'identificador_traccar' => "qa-$key-$suffix", 'activo' => true, 'activado_en' => $now,
        ]);
    }
    $audit = ['created_by' => $admin, 'updated_by' => $admin];
    $activeAlert = "Aviso QA vigente $suffix";
    $expiredAlert = "Aviso QA finalizado $suffix";
    $news = "Noticia QA Diego $suffix";
    foreach ([[$activeAlert, -1, 1], [$expiredAlert, -3, -2]] as [$title, $start, $end]) {
        DB::table('alertas')->insert($stamps + $audit + [
            'titulo' => $title, 'descripcion' => 'Dato de aceptación sintético.',
            'tipo' => 'informativa', 'severidad' => 'baja',
            'fecha_inicio' => $now->copy()->addDays($start), 'fecha_fin' => $now->copy()->addDays($end),
        ]);
    }
    DB::table('noticias')->insert($stamps + $audit + [
        'titulo' => $news, 'descripcion' => 'Dato de aceptación sintético.',
        'publicado' => true, 'fecha_publicacion' => $now->copy()->subMinute(),
    ]);
    $olderNews = "Noticia QA posterior $suffix";
    DB::table('noticias')->insert($stamps + $audit + [
        'titulo' => $olderNews, 'descripcion' => 'Noticia publicada detrás del primer lote de QA.',
        'publicado' => true, 'fecha_publicacion' => $now->copy()->subDays(2),
    ]);
    $noticiasRecientes = [];
    for ($i = 1; $i < 50; $i++) {
        $noticiasRecientes[] = $stamps + $audit + [
            'titulo' => "Noticia QA lote $suffix $i", 'descripcion' => 'Dato de aceptación sintético.',
            'publicado' => true, 'fecha_publicacion' => $now->copy()->subHours(1)->addSeconds($i),
        ];
    }
    DB::table('noticias')->insert($noticiasRecientes);
    $routeName = "Ruta QA Diego $suffix";
    $transport = DB::table('medios_transporte')->value('id');
    $routeId = DB::table('rutas')->insertGetId($stamps + $audit + [
        'transporte_id' => $transport, 'nombre' => $routeName, 'activo' => true, 'piloto' => true,
    ]);
    $plateA = 'ATA' . strtoupper($suffix);
    $plateB = 'ATB' . strtoupper($suffix);
    foreach ([[$orgA, $plateA, "ATDD-A-$suffix"], [$orgB, $plateB, "ATDD-B-$suffix"]] as [$org, $placa, $codigo]) {
        DB::table('vehiculos')->insert($stamps + [
            'ruta_id' => $routeId, 'organizacion_id' => $org, 'codigo' => $codigo,
            'placa' => $placa, 'capacidad' => 20, 'activo' => true,
        ]);
    }
    $publicRouteId = $routeId;
    $publicRouteName = $routeName;
    $publicRouteState = null;
    $preparedRoute = getenv('RUTIKAL_FIXTURE_PUBLIC_ROUTE');
    if ($preparedRoute !== false) {
        $rutaPublica = DB::table('rutas')->where('id', $preparedRoute)->where('activo', true)
            ->whereNull('deleted_at')->where('nombre', 'like', 'Ruta QA Diego %')->first();
        if ($rutaPublica === null) {
            throw new RuntimeException('La ficha requiere una ruta QA sintética activa.');
        }
        $publicRouteId = $rutaPublica->id;
        $publicRouteName = $rutaPublica->nombre;
        $publicRouteState = base64_encode(json_encode([
            'id' => $rutaPublica->id, 'activo' => $rutaPublica->activo, 'color' => $rutaPublica->color,
            'updated_by' => $rutaPublica->updated_by, 'updated_at' => $rutaPublica->updated_at,
        ], JSON_THROW_ON_ERROR));
    }
    return compact('suffix', 'adminEmail', 'orgEmail', 'password', 'nameA', 'nameB',
        'activeAlert', 'expiredAlert', 'news', 'olderNews', 'routeName', 'routeId', 'plateA', 'plateB',
        'publicRouteId', 'publicRouteName', 'publicRouteState');
});
echo json_encode($fixture, JSON_THROW_ON_ERROR);
