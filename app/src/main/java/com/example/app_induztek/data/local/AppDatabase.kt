package com.example.app_induztek.data.local

import com.example.app_induztek.data.local.dao.InspeccionDao
import com.example.app_induztek.data.local.dao.EmpresaAsignadaDao
import com.example.app_induztek.data.local.entities.InspeccionEquipoEntity
import com.example.app_induztek.data.local.entities.InspeccionEntity
import com.example.app_induztek.data.local.entities.EmpresaAsignadaEntity
import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.room.withTransaction
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.app_induztek.data.local.dao.EquipoDao
import com.example.app_induztek.data.local.dao.InstalacionDao
import com.example.app_induztek.data.local.dao.MedicionDao
import com.example.app_induztek.data.local.dao.ProtocoloDao
import com.example.app_induztek.data.local.dao.RolDao
import com.example.app_induztek.data.local.dao.TipoEquipoDao
import com.example.app_induztek.data.local.dao.UsuarioDao
import com.example.app_induztek.data.local.dao.VisitaDao
import com.example.app_induztek.data.local.entities.EquipoEntity
import com.example.app_induztek.data.local.entities.InstalacionEntity
import com.example.app_induztek.data.local.entities.MedicionEntity
import com.example.app_induztek.data.local.entities.ProtocoloEntity
import com.example.app_induztek.data.local.entities.RolEntity
import com.example.app_induztek.data.local.entities.TipoEquipoEntity
import com.example.app_induztek.data.local.entities.UsuarioEntity
import com.example.app_induztek.data.local.entities.VisitaEntity
import com.example.app_induztek.security.PasswordHasher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

@Database(
    entities = [
        RolEntity::class,
        UsuarioEntity::class,
        InstalacionEntity::class,
        TipoEquipoEntity::class,
        EquipoEntity::class,
        VisitaEntity::class,
        ProtocoloEntity::class,
        MedicionEntity::class,
        EmpresaAsignadaEntity::class,
        InspeccionEntity::class,
        InspeccionEquipoEntity::class
    ],
    version = 10,
    exportSchema = true
)
abstract class AppDatabase : RoomDatabase() {

    abstract fun rolDao(): RolDao

    abstract fun usuarioDao(): UsuarioDao

    abstract fun tipoEquipoDao(): TipoEquipoDao

    abstract fun instalacionDao(): InstalacionDao

    abstract fun equipoDao(): EquipoDao

    abstract fun visitaDao(): VisitaDao

    abstract fun protocoloDao(): ProtocoloDao

    abstract fun medicionDao(): MedicionDao

    abstract fun empresaAsignadaDao(): EmpresaAsignadaDao

    abstract fun inspeccionDao(): InspeccionDao

    suspend fun ensureSeeded() {
        withTransaction {
            if (rolDao().countRoles() == 0) {
                seed()
            }
        }
    }

    private suspend fun seed() {
        val roles = listOf(
            RolEntity(id_rol = 1, codigo = "TECNICO", nombre = "P-01 Técnico de terreno"),
            RolEntity(id_rol = 2, codigo = "INGENIERO", nombre = "P-02 Ingeniero de pruebas"),
            RolEntity(id_rol = 3, codigo = "SUPERVISOR", nombre = "P-03 Supervisor"),
            RolEntity(id_rol = 4, codigo = "CLIENTE", nombre = "P-04 Cliente: cuenta empresa")
        )
        rolDao().insertRoles(roles)

        val tecnicoSalt = PasswordHasher.newSalt()
        val clienteSalt = PasswordHasher.newSalt()

        val usuarios = listOf(
            UsuarioEntity(
                id_usuario = 1,
                id_rol = 1,
                rut = "16.782.910-4",
                nombre = "Juan Pérez",
                correo = "tecnico@induztek.cl",
                password_hash = PasswordHasher.hash("tecnico123", tecnicoSalt),
                password_salt = tecnicoSalt,
                telefono = "+56 9 8765 4321",
                activo = true
            ),
            UsuarioEntity(
                id_usuario = 10,
                id_rol = 4,
                rut = "76.543.210-K",
                nombre = "Minera del Norte SpA",
                correo = "cliente@mineranorte.cl",
                password_hash = PasswordHasher.hash("cliente123", clienteSalt),
                password_salt = clienteSalt,
                telefono = "+56 2 2345 6789",
                giro = "Minería y Concentrado de Cobre",
                contacto_nombre = "Carlos Mendoza",
                contacto_cargo = "Jefe Mantenimiento Eléctrico",
                activo = true
            )
        )
        usuarioDao().insertUsuarios(usuarios)

        val tipos = listOf(
            TipoEquipoEntity(id_tipo_equipo = 1, nombre = "Transformador", clasificacion = "PRIMARIO"),
            TipoEquipoEntity(id_tipo_equipo = 2, nombre = "Interruptor", clasificacion = "PRIMARIO"),
            TipoEquipoEntity(id_tipo_equipo = 3, nombre = "Celda MT", clasificacion = "PRIMARIO")
        )
        tipoEquipoDao().insertTiposEquipo(tipos)

        val instalaciones = listOf(
            InstalacionEntity(
                id_instalacion = 1,
                id_usuario_cliente = 10,
                codigo = "SE-IND-102",
                nombre = "Planta Norte",
                ubicacion = "Km 45 Ruta 5 Norte, Lampa",
                observaciones_acceso = "Inducción básica de seguridad requerida al ingreso",
                ultima_actividad = "15 may. 2026"
            ),
            InstalacionEntity(
                id_instalacion = 2,
                id_usuario_cliente = 10,
                codigo = "SE-MDN-01",
                nombre = "Planta Concentradora",
                ubicacion = "Patio 110 kV, Edificio Concentradora",
                observaciones_acceso = "EPP completo y permiso de trabajo en altura",
                ultima_actividad = "15 may. 2026"
            ),
            InstalacionEntity(
                id_instalacion = 3,
                id_usuario_cliente = 10,
                codigo = "SE-MDN-02",
                nombre = "Planta Chancado",
                ubicacion = "Sector Chancado Primario",
                observaciones_acceso = "Coordinar con operador de sala de control",
                ultima_actividad = "10 may. 2026"
            )
        )
        instalacionDao().insertInstalaciones(instalaciones)

        val equipos = listOf(
            EquipoEntity(
                id_equipo = 1,
                id_instalacion = 1,
                tag = "Transformador T-01",
                id_tipo_equipo = 1,
                marca = "ABB",
                modelo = "Resibloc 1000",
                numero_serie = "ABB-TR-9982",
                potencia_kva = 1000.0,
                tension_primaria_kv = 13.2,
                tension_secundaria_kv = 0.42,
                corriente_nominal_a = 256.5
            ),
            EquipoEntity(
                id_equipo = 2,
                id_instalacion = 1,
                tag = "Interruptor INT-01",
                id_tipo_equipo = 2,
                marca = "Schneider",
                modelo = "Evolis 24kV",
                numero_serie = "SCH-SW-4412",
                potencia_kva = 0.0,
                tension_primaria_kv = 24.0,
                tension_secundaria_kv = 0.0,
                corriente_nominal_a = 630.0
            ),
            EquipoEntity(
                id_equipo = 3,
                id_instalacion = 2,
                tag = "Transformador T-02",
                id_tipo_equipo = 1,
                marca = "Siemens",
                modelo = "Geafol 1500",
                numero_serie = "SIE-TR-1123",
                potencia_kva = 1500.0,
                tension_primaria_kv = 23.0,
                tension_secundaria_kv = 0.40,
                corriente_nominal_a = 380.0
            )
        )
        equipoDao().insertEquipos(equipos)

        val visitas = listOf(
            VisitaEntity(
                id_visita = 1,
                numero_ot = "OT-2026-1187",
                id_instalacion = 1,
                fecha = "15-05-2026",
                tipo_visita = "PRUEBAS_Y_MANT",
                id_tecnico = 1
            ),
            VisitaEntity(
                id_visita = 2,
                numero_ot = "OT-2026-1140",
                id_instalacion = 2,
                fecha = "10-05-2026",
                tipo_visita = "SOLO_PRUEBAS",
                id_tecnico = 1
            )
        )
        visitaDao().insertVisitas(visitas)

        val protocolos = listOf(
            ProtocoloEntity(
                id_protocolo = 1,
                numero = "PT-2025-0008",
                id_visita = 2,
                id_equipo = 3,
                id_usuario_registra = 1,
                fecha_hora_prueba = "15 may. 2025, 09:15",
                temperatura_c = 21.5,
                humedad_pct = 42.0,
                descripcion_mantenimiento = "Pruebas de aislación y relación de transformación.",
                observaciones = "Equipo operando en condiciones normales. Parámetros conformes.",
                estado = "FORMALIZADO",
                resultado = "APROBADO",
                sincronizado = true
            ),
            ProtocoloEntity(
                id_protocolo = 2,
                numero = "PT-2025-0007",
                id_visita = 1,
                id_equipo = 2,
                id_usuario_registra = 1,
                fecha_hora_prueba = "10 may. 2025, 14:30",
                temperatura_c = 24.0,
                humedad_pct = 40.0,
                descripcion_mantenimiento = "Verificación de resistencia de contactos.",
                observaciones = "Contactos dentro de norma IEEE.",
                estado = "FORMALIZADO",
                resultado = "APROBADO",
                sincronizado = true
            )
        )
        protocoloDao().insertProtocolos(protocolos)

        val mediciones = listOf(
            MedicionEntity(
                id_medicion = 1,
                id_protocolo = 1,
                parametro_codigo = "V_PRIM",
                parametro_nombre = "Tensión Primario",
                valor = "23000",
                unidad = "V",
                estado_alerta = "OK"
            ),
            MedicionEntity(
                id_medicion = 2,
                id_protocolo = 1,
                parametro_codigo = "V_SEC",
                parametro_nombre = "Tensión Secundario",
                valor = "400",
                unidad = "V",
                estado_alerta = "OK"
            ),
            MedicionEntity(
                id_medicion = 3,
                id_protocolo = 1,
                parametro_codigo = "I_NOM",
                parametro_nombre = "Corriente",
                valor = "378.2",
                unidad = "A",
                estado_alerta = "OK"
            ),
            MedicionEntity(
                id_medicion = 4,
                id_protocolo = 1,
                parametro_codigo = "R_AISL",
                parametro_nombre = "Resistencia Aislamiento",
                valor = "> 1000",
                unidad = "MΩ",
                estado_alerta = "OK"
            ),
            MedicionEntity(
                id_medicion = 5,
                id_protocolo = 1,
                parametro_codigo = "T_ACEITE",
                parametro_nombre = "Temperatura Aceite",
                valor = "41.5",
                unidad = "°C",
                estado_alerta = "OK"
            )
        )
        medicionDao().insertMediciones(mediciones)
    }

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        val MIGRATION_4_5: Migration = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE usuarios ADD COLUMN password_salt TEXT NOT NULL DEFAULT ''")
                val filas = mutableListOf<Pair<Int, String>>()
                db.query("SELECT id_usuario, password_hash FROM usuarios").use { cursor ->
                    while (cursor.moveToNext()) {
                        filas.add(cursor.getInt(0) to cursor.getString(1))
                    }
                }
                filas.forEach { (idUsuario, passwordEnTextoPlano) ->
                    val salt = PasswordHasher.newSalt()
                    val hash = PasswordHasher.hash(passwordEnTextoPlano, salt)
                    db.execSQL(
                        "UPDATE usuarios SET password_hash = ?, password_salt = ? WHERE id_usuario = ?",
                        arrayOf(hash, salt, idUsuario)
                    )
                }
            }
        }

        val MIGRATION_6_7: Migration = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("UPDATE roles SET codigo = 'SUPERVISOR', nombre = 'P-03 Supervisor' WHERE id_rol = 3")
            }
        }

        val MIGRATION_5_6: Migration = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `visitas_new` (" +
                        "`id_visita` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`numero_ot` TEXT NOT NULL, " +
                        "`id_instalacion` INTEGER NOT NULL, " +
                        "`fecha` TEXT NOT NULL, " +
                        "`tipo_visita` TEXT NOT NULL, " +
                        "`id_ingeniero_cargo` INTEGER NOT NULL, " +
                        "`id_tecnico` INTEGER, " +
                        "FOREIGN KEY(`id_instalacion`) REFERENCES `instalaciones`(`id_instalacion`) ON UPDATE NO ACTION ON DELETE CASCADE , " +
                        "FOREIGN KEY(`id_tecnico`) REFERENCES `usuarios`(`id_usuario`) ON UPDATE NO ACTION ON DELETE SET NULL )"
                )
                db.execSQL(
                    "INSERT INTO `visitas_new` (`id_visita`, `numero_ot`, `id_instalacion`, `fecha`, `tipo_visita`, `id_ingeniero_cargo`, `id_tecnico`) " +
                        "SELECT `id_visita`, `numero_ot`, `id_instalacion`, `fecha`, `tipo_visita`, `id_ingeniero_cargo`, " +
                        "(SELECT u.`id_usuario` FROM `usuarios` u INNER JOIN `roles` r ON u.`id_rol` = r.`id_rol` WHERE r.`codigo` = 'TECNICO' ORDER BY u.`id_usuario` LIMIT 1) " +
                        "FROM `visitas`"
                )
                db.execSQL("DROP TABLE `visitas`")
                db.execSQL("ALTER TABLE `visitas_new` RENAME TO `visitas`")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_visitas_numero_ot` ON `visitas` (`numero_ot`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_visitas_id_instalacion` ON `visitas` (`id_instalacion`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_visitas_id_tecnico` ON `visitas` (`id_tecnico`)")
            }
        }

        val MIGRATION_7_8: Migration = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE protocolos ADD COLUMN foto_url TEXT")
                db.execSQL("ALTER TABLE protocolos ADD COLUMN motivo_rechazo TEXT")
            }
        }

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: run {
                    val instance = Room.databaseBuilder(
                        context.applicationContext,
                        AppDatabase::class.java,
                        "induztek_database.db"
                    )
                        .addMigrations(MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8, MIGRATION_8_9, MIGRATION_9_10)
                        .build()
                    INSTANCE = instance
                    scope.launch { instance.ensureSeeded() }
                    instance
                }
            }
        }
    }
}
