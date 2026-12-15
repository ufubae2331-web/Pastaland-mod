--!strict
-- Misiones diarias: cada día tocan 3 distintas, iguales para el mismo jugador durante todo el día.
export type Definicion = {
	id: string,
	emoji: string,
	texto: string, -- {n} = cantidad, {salsa} = salsa elegida
	minimo: number,
	maximo: number,
	premio: number, -- monedas base (se multiplican por el mejor pueblo)
	esMaximo: boolean?, -- cuenta el mejor valor, no la suma (combos)
}

local lista: { Definicion } = {
	{ id = "servir", emoji = "🍝", texto = "Sirve {n} platos", minimo = 8, maximo = 20, premio = 200 },
	{ id = "salsa", emoji = "🥫", texto = "Sirve {n} platos con salsa {salsa}", minimo = 3, maximo = 7, premio = 250 },
	{ id = "monedaCamino", emoji = "🪙", texto = "Recoge {n} monedas en la carretera", minimo = 8, maximo = 20, premio = 150 },
	{ id = "dia", emoji = "🌙", texto = "Completa {n} días de servicio", minimo = 2, maximo = 4, premio = 300 },
	{ id = "combo", emoji = "🔥", texto = "Consigue un combo x{n}", minimo = 4, maximo = 8, premio = 250, esMaximo = true },
	{ id = "amasar", emoji = "🥖", texto = "Amasa {n} veces durante los viajes", minimo = 40, maximo = 120, premio = 150 },
	{ id = "vip", emoji = "👑", texto = "Atiende a {n} cliente(s) VIP", minimo = 1, maximo = 2, premio = 400 },
	{ id = "amigos", emoji = "🤝", texto = "Completa {n} día(s) jugando con más gente", minimo = 1, maximo = 2, premio = 400 },
}

local porId: { [string]: Definicion } = {}
for _, d in lista do
	porId[d.id] = d
end

local POR_DIA = 3

local function texto(definicion: Definicion, cantidad: number, salsa: string?): string
	local t = definicion.texto:gsub("{n}", tostring(cantidad))
	t = t:gsub("{salsa}", salsa or "")
	return definicion.emoji .. " " .. t
end

return {
	lista = lista,
	porId = porId,
	POR_DIA = POR_DIA,
	texto = texto,
}
