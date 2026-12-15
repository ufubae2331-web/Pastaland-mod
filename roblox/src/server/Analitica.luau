-- Estadísticas con AnalyticsService (se ven en el Creator Dashboard → Analytics).
-- Todo va dentro de pcall: si el servicio falla (por ejemplo en Studio), el juego sigue igual.
local AnalyticsService = game:GetService("AnalyticsService")

local Analitica = {}

-- Pasos del embudo de los jugadores nuevos: así se ve en qué punto se van.
Analitica.PASOS = {
	entra = { 1, "Entra al juego" },
	partida = { 2, "Empieza su primera partida" },
	llega = { 3, "Llega a su primer pueblo" },
	plato = { 4, "Sirve su primer plato" },
	dia = { 5, "Completa su primer día" },
	mejora = { 6, "Compra su primera mejora" },
}

local hechos: { [Player]: { [string]: boolean } } = {}

function Analitica.paso(jugador: Player, nombre: string)
	local paso = Analitica.PASOS[nombre]
	if not paso then
		return
	end
	hechos[jugador] = hechos[jugador] or {}
	if hechos[jugador][nombre] then
		return
	end
	hechos[jugador][nombre] = true
	pcall(function()
		AnalyticsService:LogOnboardingFunnelStepEvent(jugador, paso[1], paso[2])
	end)
end

-- Monedas que entran (fuente) o salen (gasto), agrupadas para no mandar un evento por moneda.
function Analitica.monedas(jugador: Player, entran: boolean, cantidad: number, saldo: number, motivo: string, articulo: string?)
	if cantidad <= 0 then
		return
	end
	pcall(function()
		AnalyticsService:LogEconomyEvent(
			jugador,
			if entran then Enum.AnalyticsEconomyFlowType.Source else Enum.AnalyticsEconomyFlowType.Sink,
			"Monedas",
			math.floor(cantidad),
			math.floor(saldo),
			motivo,
			articulo
		)
	end)
end

function Analitica.evento(jugador: Player, nombre: string, valor: number?)
	pcall(function()
		AnalyticsService:LogCustomEvent(jugador, nombre, valor or 1)
	end)
end

function Analitica.olvidar(jugador: Player)
	hechos[jugador] = nil
end

return Analitica
