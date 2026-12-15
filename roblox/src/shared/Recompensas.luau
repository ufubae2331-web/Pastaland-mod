--!strict
-- Recompensa diaria (racha de 7 días) y regalos por tiempo jugado en la sesión.
local Recompensas = {}

-- Monedas base de cada día de la racha (se multiplican por el mejor pueblo desbloqueado).
Recompensas.DIARIO = { 100, 150, 250, 400, 600, 900, 2000 }

-- Minutos jugados en esta sesión para cada regalo y su premio base.
Recompensas.REGALOS = {
	{ minutos = 3, monedas = 60 },
	{ minutos = 10, monedas = 200 },
	{ minutos = 20, monedas = 500 },
	{ minutos = 35, monedas = 1200 },
}

-- Ganancias sin conexión: como mucho 8 horas, y solo si tienes el Ayudante Ñoqui.
Recompensas.HORAS_MAX_DESCONECTADO = 8
Recompensas.FACTOR_DESCONECTADO = 0.25

function Recompensas.dia(ahora: number): number
	return math.floor(ahora / 86400)
end

return Recompensas
