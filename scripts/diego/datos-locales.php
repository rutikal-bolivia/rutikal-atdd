<?php
require '/var/www/html/vendor/autoload.php';
$app = require '/var/www/html/bootstrap/app.php';
$app->make(Illuminate\Contracts\Console\Kernel::class)->bootstrap();

use Illuminate\Support\Facades\DB;
use Illuminate\Support\Facades\Hash;

if (config('database.connections.mysql.host') !== 'db') {
    throw new RuntimeException('Se requiere el MySQL del proyecto local.');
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
    $routeName = "Ruta QA Diego $suffix";
    $transport = DB::table('medios_transporte')->value('id');
    $routeId = DB::table('rutas')->insertGetId($stamps + $audit + [
        'transporte_id' => $transport, 'nombre' => $routeName, 'activo' => true, 'piloto' => true,
    ]);
    return compact('suffix', 'adminEmail', 'orgEmail', 'password', 'nameA', 'nameB',
        'activeAlert', 'expiredAlert', 'news', 'routeName', 'routeId');
});
echo json_encode($fixture, JSON_THROW_ON_ERROR);
