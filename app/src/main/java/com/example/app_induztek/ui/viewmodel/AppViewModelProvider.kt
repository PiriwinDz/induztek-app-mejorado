package com.example.app_induztek.ui.viewmodel

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.app_induztek.InduztekApplication

object AppViewModelProvider {

    val Factory: ViewModelProvider.Factory = viewModelFactory {
        initializer {
            val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as InduztekApplication
            LoginViewModel(app.container.repository, app.container.session, app.container.messages)
        }
        initializer {
            val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as InduztekApplication
            PerfilViewModel(app.container.repository, app.container.session, app.container.messages)
        }
        initializer {
            val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as InduztekApplication
            ShellViewModel(app.container.session, app.container.messages)
        }
        initializer {
            val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as InduztekApplication
            TecnicoViewModel(app.container.repository, app.container.session, app.container.messages, app.container.inspecciones, app.container.programarEnvio)
        }
        initializer {
            val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as InduztekApplication
            InspeccionViewModel(app.container.inspecciones, app.container.session, app.container.messages, app.container.programarEnvio)
        }
        initializer {
            val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as InduztekApplication
            EmpresasViewModel(app.container.repository, app.container.messages)
        }
        initializer {
            val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as InduztekApplication
            ClienteViewModel(app.container.repository, app.container.session, app.container.messages)
        }
        initializer {
            val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as InduztekApplication
            SupervisorViewModel(app.container.repository, app.container.session, app.container.messages)
        }
        initializer {
            val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as InduztekApplication
            SolicitudCuentaViewModel(app.container.repository)
        }
    }
}
