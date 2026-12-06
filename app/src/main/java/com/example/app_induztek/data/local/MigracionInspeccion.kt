package com.example.app_induztek.data.local

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

val MIGRATION_8_9: Migration = object : Migration(8, 9) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `empresa_asignada` (
                `id_asignacion` INTEGER NOT NULL,
                `id_cliente` INTEGER NOT NULL,
                `id_tecnico` INTEGER NOT NULL,
                `nombre` TEXT NOT NULL,
                `fecha_visita` TEXT,
                PRIMARY KEY(`id_asignacion`)
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_empresa_asignada_id_tecnico` ON `empresa_asignada` (`id_tecnico`)")

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `inspeccion` (
                `id_inspeccion` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `id_tecnico` INTEGER NOT NULL,
                `id_cliente` INTEGER NOT NULL,
                `nombre_cliente` TEXT NOT NULL,
                `estado` TEXT NOT NULL,
                `paso_actual` INTEGER NOT NULL,
                `subestacion_nueva` INTEGER NOT NULL,
                `id_instalacion_servidor` INTEGER,
                `sub_codigo` TEXT NOT NULL,
                `sub_nombre` TEXT NOT NULL,
                `sub_ubicacion` TEXT NOT NULL,
                `sub_observaciones` TEXT NOT NULL,
                `latitud` REAL,
                `longitud` REAL,
                `precision_m` REAL,
                `fecha_finalizada` TEXT,
                `error` TEXT,
                `paso_error` INTEGER
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_inspeccion_id_tecnico` ON `inspeccion` (`id_tecnico`)")

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `inspeccion_equipo` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `id_inspeccion` INTEGER NOT NULL,
                `orden` INTEGER NOT NULL,
                `es_nuevo` INTEGER NOT NULL,
                `id_equipo_servidor` INTEGER,
                `id_tipo_equipo` INTEGER NOT NULL,
                `tag` TEXT NOT NULL,
                `marca` TEXT NOT NULL,
                `modelo` TEXT NOT NULL,
                `numero_serie` TEXT NOT NULL,
                `anio_fabricacion` INTEGER,
                `potencia_kva` REAL,
                `tension_primaria_kv` REAL,
                `tension_secundaria_kv` REAL,
                `corriente_nominal_a` REAL,
                `observaciones_equipo` TEXT NOT NULL,
                `v_prim` TEXT NOT NULL,
                `v_sec` TEXT NOT NULL,
                `i_nom` TEXT NOT NULL,
                `r_aisl` TEXT NOT NULL,
                `t_aceite` TEXT NOT NULL,
                `h_rel` TEXT NOT NULL,
                `comentario` TEXT NOT NULL,
                `foto_path` TEXT,
                `id_protocolo_local` INTEGER,
                `error` TEXT,
                FOREIGN KEY(`id_inspeccion`) REFERENCES `inspeccion`(`id_inspeccion`) ON UPDATE NO ACTION ON DELETE CASCADE
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_inspeccion_equipo_id_inspeccion` ON `inspeccion_equipo` (`id_inspeccion`)")
    }
}

val MIGRATION_9_10: Migration = object : Migration(9, 10) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `inspeccion_equipo` ADD COLUMN `tipo_nuevo` TEXT")
    }
}
