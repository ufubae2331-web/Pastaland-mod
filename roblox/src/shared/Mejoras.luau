--!strict
-- Mejoras permanentes que se compran con monedas (se pierden al renacer).
export type Mejora = {
	id: string,
	nombre: string,
	emoji: string,
	descripcion: string,
	costeBase: number,
	crecimiento: number,
	maximo: number?,
	valor: (nivel: number) -> number,
	texto: (valor: number) -> string,
}

local lista: { Mejora } = {
	{
		id = "gourmet",
		nombre = "Receta de la Abuela",
		emoji = "👵",
		descripcion = "Cada plato vale más",
		costeBase = 60,
		crecimiento = 1.55,
		valor = function(n)
			return 1 + 0.25 * n
		end,
		texto = function(v)
			return string.format("×%.2f monedas", v)
		end,
	},
	{
		id = "olla",
		nombre = "Olla Turbo",
		emoji = "🔥",
		descripcion = "La pasta se cocina más rápido",
		costeBase = 50,
		crecimiento = 1.6,
		maximo = 20,
		valor = function(n)
			return 0.9 ^ n
		end,
		texto = function(v)
			return string.format("%d%% del tiempo", math.floor(v * 100 + 0.5))
		end,
	},
	{
		id = "cartel",
		nombre = "Cartel Brillante",
		emoji = "✨",
		descripcion = "Llegan clientes más seguido",
		costeBase = 80,
		crecimiento = 1.6,
		maximo = 15,
		valor = function(n)
			return 0.93 ^ n
		end,
		texto = function(v)
			return string.format("cada %d%% del tiempo", math.floor(v * 100 + 0.5))
		end,
	},
	{
		id = "musica",
		nombre = "Música Alegre",
		emoji = "🎵",
		descripcion = "Los clientes esperan más contentos",
		costeBase = 70,
		crecimiento = 1.5,
		maximo = 15,
		valor = function(n)
			return 1 + 0.1 * n
		end,
		texto = function(v)
			return string.format("×%.1f paciencia", v)
		end,
	},
	{
		id = "propinas",
		nombre = "Propinas Doradas",
		emoji = "🪙",
		descripcion = "Servir rápido da propinas más grandes",
		costeBase = 150,
		crecimiento = 1.6,
		valor = function(n)
			return 0.3 + 0.15 * n
		end,
		texto = function(v)
			return string.format("hasta +%d%%", math.floor(v * 100 + 0.5))
		end,
	},
	{
		id = "motor",
		nombre = "Motor Cohete",
		emoji = "🚀",
		descripcion = "La autocaravana viaja más rápido",
		costeBase = 90,
		crecimiento = 1.5,
		maximo = 15,
		valor = function(n)
			return 1 + 0.1 * n
		end,
		texto = function(v)
			return string.format("×%.1f velocidad", v)
		end,
	},
	{
		id = "rodillo",
		nombre = "Rodillo Mágico",
		emoji = "🥖",
		descripcion = "Más masa fresca por cada toque en el viaje",
		costeBase = 40,
		crecimiento = 1.45,
		valor = function(n)
			return 1 + n
		end,
		texto = function(v)
			return string.format("+%d masa por toque", v)
		end,
	},
	{
		id = "ollaGrande",
		nombre = "Olla Gigante",
		emoji = "🍲",
		descripcion = "Caben más platos en la olla a la vez",
		costeBase = 200,
		crecimiento = 2.3,
		maximo = 6,
		valor = function(n)
			return 2 + n
		end,
		texto = function(v)
			return string.format("%d a la vez", v)
		end,
	},
	{
		id = "ayudante",
		nombre = "Ayudante Ñoqui",
		emoji = "🤖",
		descripcion = "Un robot que sirve platos él solito",
		costeBase = 500,
		crecimiento = 1.8,
		maximo = 10,
		valor = function(n)
			return n * 2
		end,
		texto = function(v)
			return string.format("%d platos por minuto", v)
		end,
	},
}

local porId: { [string]: Mejora } = {}
for _, m in lista do
	porId[m.id] = m
end

local function coste(mejora: Mejora, nivel: number): number
	return math.floor(mejora.costeBase * mejora.crecimiento ^ nivel)
end

local function valor(id: string, nivel: number): number
	return porId[id].valor(nivel)
end

return {
	lista = lista,
	porId = porId,
	coste = coste,
	valor = valor,
}
