/*
 * Lançador — a tela Previsão do tempo: uma lista, um item por informação.
 * Só abre com dados de menos de uma hora; quem decide é Tempo.
 *
 * Copyright (C) 2026 Lucas Antonio Ferreira de Oliveira
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package br.lancador

import android.app.Activity
import android.os.Bundle
import android.widget.ArrayAdapter

class Previsao : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Tempo.iniciar(applicationContext) // caso o processo tenha sido refeito com esta tela aberta
        val l = Lista.tela(this)
        l.adapter = ArrayAdapter(this, android.R.layout.simple_list_item_1, Tempo.itens(this))
    }
}
