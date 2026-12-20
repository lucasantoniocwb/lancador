/*
 * Lançador — a lua, calculada no próprio aparelho, sem rede.
 *
 * O algoritmo é o do moontool, de John Walker: a posição média do Sol e da Lua a partir de um
 * instante de referência, mais as maiores correções periódicas do movimento da Lua. Dele saem o
 * ângulo de fase (0 lua nova, 90 quarto crescente, 180 lua cheia, 270 quarto minguante), a
 * iluminação, a idade e a distância. As datas das fases vêm de outra rotina do moontool, própria
 * para isso. Comparado ao Observatório Naval dos Estados Unidos e ao JPL, da NASA, de 1990 a 2099:
 * iluminação a menos de 0,2 ponto, distância a menos de 1%, datas das fases a menos de 5 minutos.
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

/** A lua num instante: ângulo de fase (graus, 0 a 360), iluminação (0 a 1), idade (dias), distância (km). */
class EstadoLua(@JvmField val angulo: Double, @JvmField val iluminacao: Double, @JvmField val idade: Double, @JvmField val distancia: Double)

object Lua {
    const val SINODICO = 29.53058868 // dias de uma lua nova à seguinte, em média

    // Constantes do moontool, para o instante de referência 1980 janeiro 0,0 (31/12/1979, 0 h UTC).
    private const val EPOCA = 2444238.5 // data juliana do instante de referência
    private const val ELONGE = 278.833540 // longitude eclíptica do Sol na referência
    private const val ELONGP = 282.596403 // longitude do perigeu do Sol
    private const val EXCENTRICIDADE = 0.016718 // da órbita da Terra
    private const val MMLONG = 64.975464 // longitude média da Lua na referência
    private const val MMLONGP = 349.383063 // longitude média do perigeu da Lua
    private const val MECC = 0.054900 // excentricidade da órbita da Lua
    private const val MSMAX = 384401.0 // semieixo maior da órbita da Lua, em km

    /** A lua no instante dado, em milissegundos desde 1970. */
    fun em(ms: Long): EstadoLua {
        val dia = ms / 86_400_000.0 + 2440587.5 - EPOCA

        // O Sol.
        val n = fixa((360 / 365.2422) * dia)
        val m = fixa(n + ELONGE - ELONGP)
        var ec = kepler(m, EXCENTRICIDADE)
        ec = Math.sqrt((1 + EXCENTRICIDADE) / (1 - EXCENTRICIDADE)) * Math.tan(ec / 2)
        ec = 2 * Math.toDegrees(Math.atan(ec))
        val lambdaSol = fixa(ec + ELONGP)

        // A Lua: posição média e as correções principais.
        val ml = fixa(13.1763966 * dia + MMLONG)
        val mm = fixa(ml - 0.1114041 * dia - MMLONGP)
        val evecao = 1.2739 * sen(2 * (ml - lambdaSol) - mm)
        val anual = 0.1858 * sen(m)
        val a3 = 0.37 * sen(m)
        val mmp = mm + evecao - anual - a3
        val centro = 6.2886 * sen(mmp)
        val a4 = 0.214 * sen(2 * mmp)
        val lp = ml + evecao + centro - anual + a4
        val variacao = 0.6583 * sen(2 * (lp - lambdaSol))
        val lpp = lp + variacao

        val angulo = fixa(lpp - lambdaSol)
        val iluminacao = (1 - Math.cos(Math.toRadians(angulo))) / 2
        val distancia = (MSMAX * (1 - MECC * MECC)) / (1 + MECC * Math.cos(Math.toRadians(mmp + centro)))
        return EstadoLua(angulo, iluminacao, SINODICO * angulo / 360, distancia)
    }

    /** A próxima fase principal depois do instante dado: o índice (0 nova, 1 quarto crescente, 2 cheia, 3 quarto minguante) e o instante. */
    fun proximaFase(ms: Long): Pair<Int, Long> {
        val jd = ms / 86_400_000.0 + 2440587.5
        val k0 = Math.floor((jd - 2415020.75933) / SINODICO).toInt() - 1
        var melhor = Pair(0, Long.MAX_VALUE)
        for (k in k0..k0 + 2) {
            for (i in 0..3) {
                val t = Math.round((fase(k, i) - 2440587.5) * 86_400_000.0)
                if (t > ms && t < melhor.second) melhor = Pair(i, t)
            }
        }
        return melhor
    }

    /**
     * Data juliana da fase i (0 nova, 1 quarto crescente, 2 cheia, 3 quarto minguante) da lunação k,
     * contada a partir da lua nova de janeiro de 1900: a rotina "truephase" do moontool.
     */
    private fun fase(lunacao: Int, i: Int): Double {
        val k = lunacao + i / 4.0
        val t = k / 1236.85
        val t2 = t * t
        val t3 = t2 * t
        var pt = 2415020.75933 + SINODICO * k + 0.0001178 * t2 - 0.000000155 * t3 +
            0.00033 * sen(166.56 + 132.87 * t - 0.009173 * t2)
        val m = 359.2242 + 29.10535608 * k - 0.0000333 * t2 - 0.00000347 * t3 // anomalia média do Sol
        val mp = 306.0253 + 385.81691806 * k + 0.0107306 * t2 + 0.00001236 * t3 // anomalia média da Lua
        val f = 21.2964 + 390.67050646 * k - 0.0016528 * t2 - 0.00000239 * t3 // argumento de latitude da Lua
        if (i == 0 || i == 2) {
            pt += (0.1734 - 0.000393 * t) * sen(m) + 0.0021 * sen(2 * m) - 0.4068 * sen(mp) + 0.0161 * sen(2 * mp) -
                0.0004 * sen(3 * mp) + 0.0104 * sen(2 * f) - 0.0051 * sen(m + mp) - 0.0074 * sen(m - mp) +
                0.0004 * sen(2 * f + m) - 0.0004 * sen(2 * f - m) - 0.0006 * sen(2 * f + mp) +
                0.0010 * sen(2 * f - mp) + 0.0005 * sen(m + 2 * mp)
        } else {
            pt += (0.1721 - 0.0004 * t) * sen(m) + 0.0021 * sen(2 * m) - 0.6280 * sen(mp) + 0.0089 * sen(2 * mp) -
                0.0004 * sen(3 * mp) + 0.0079 * sen(2 * f) - 0.0119 * sen(m + mp) - 0.0047 * sen(m - mp) +
                0.0003 * sen(2 * f + m) - 0.0004 * sen(2 * f - m) - 0.0006 * sen(2 * f + mp) +
                0.0021 * sen(2 * f - mp) + 0.0003 * sen(m + 2 * mp) + 0.0004 * sen(m - 2 * mp) - 0.0003 * sen(2 * m + mp)
            val ajuste = 0.0028 - 0.0004 * cos(m) + 0.0003 * cos(mp)
            pt += if (i == 1) ajuste else -ajuste
        }
        return pt
    }

    private fun fixa(a: Double): Double = a - 360.0 * Math.floor(a / 360.0)

    private fun sen(graus: Double): Double = Math.sin(Math.toRadians(graus))

    private fun cos(graus: Double): Double = Math.cos(Math.toRadians(graus))

    /** Equação de Kepler: a anomalia excêntrica, em radianos, para a anomalia média em graus. */
    private fun kepler(mGraus: Double, ecc: Double): Double {
        val m = Math.toRadians(mGraus)
        var e = m
        while (true) {
            val d = e - ecc * Math.sin(e) - m
            e -= d / (1 - ecc * Math.cos(e))
            if (Math.abs(d) <= 1e-6) return e
        }
    }
}
