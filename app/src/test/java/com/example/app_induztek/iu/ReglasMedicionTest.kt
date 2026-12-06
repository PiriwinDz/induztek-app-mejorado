package com.example.app_induztek.iu

import com.example.app_induztek.ui.util.CampoMedicion
import com.example.app_induztek.ui.util.ReglasMedicion
import io.kotest.matchers.shouldBe
import org.junit.Test

class ReglasMedicionTest {

    @Test
    fun temperaturaSobre45GradosActivaLaAlerta() {
        ReglasMedicion.temperaturaEnAlerta("46") shouldBe true
    }

    @Test
    fun temperaturaBajoElUmbralNoActivaLaAlerta() {
        ReglasMedicion.temperaturaEnAlerta("40") shouldBe false
    }

    @Test
    fun humedadMayorA100EsInvalida() {
        ReglasMedicion.valido(CampoMedicion.H_REL, "150") shouldBe false
    }
}
