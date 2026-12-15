--!strict
-- Mascotas ayudantes que salen de huevos y dan más monedas. Se equipan hasta 3.
local Tema = require(script.Parent.Tema)

export type Rareza = { id: string, nombre: string, color: Color3 }
export type Mascota = {
	id: string,
	nombre: string,
	emoji: string,
	rareza: string,
	bono: number, -- +X monedas (0.1 = +10 %)
	peso: number, -- probabilidad relativa en el huevo
}

local rarezas: { [string]: Rareza } = {
	comun = { id = "comun", nombre = "Común", color = Color3.fromRGB(170, 170, 190) },
	raro = { id = "raro", nombre = "Raro", color = Tema.Colores.Azul },
	epico = { id = "epico", nombre = "Épico", color = Tema.Colores.Morado },
	legendario = { id = "legendario", nombre = "Legendario", color = Tema.Colores.Naranja },
	mitico = { id = "mitico", nombre = "Mítico", color = Tema.Colores.Rosa },
}

local lista: { Mascota } = {
	{ id = "albondiga", nombre = "Albondiguita", emoji = "🧆", rareza = "comun", bono = 0.05, peso = 40 },
	{ id = "tomatito", nombre = "Tomatito", emoji = "🍅", rareza = "comun", bono = 0.06, peso = 35 },
	{ id = "quesito", nombre = "Ratón Quesito", emoji = "🐭", rareza = "raro", bono = 0.12, peso = 14 },
	{ id = "pollito", nombre = "Pollito Chef", emoji = "🐥", rareza = "raro", bono = 0.14, peso = 12 },
	{ id = "gatito", nombre = "Gato Pizzero", emoji = "🐱", rareza = "epico", bono = 0.3, peso = 5 },
	{ id = "pulpo", nombre = "Pulpo Ocho Brazos", emoji = "🐙", rareza = "epico", bono = 0.35, peso = 4 },
	{ id = "dragon", nombre = "Dragón Picante", emoji = "🐉", rareza = "legendario", bono = 0.8, peso = 1.2 },
	{ id = "unicornio", nombre = "Unicornio Pastelero", emoji = "🦄", rareza = "mitico", bono = 2.0, peso = 0.25 },
}

local porId: { [string]: Mascota } = {}
local pesoTotal = 0
for _, m in lista do
	porId[m.id] = m
	pesoTotal += m.peso
end

local MAX_EQUIPADAS = 3

-- Cada huevo cuesta un poco más que el anterior.
local function costeHuevo(abiertos: number): number
	return math.floor(400 * 1.25 ^ math.min(abiertos, 60))
end

local function sortear(azar: number): Mascota
	local objetivo = azar * pesoTotal
	for _, m in lista do
		objetivo -= m.peso
		if objetivo <= 0 then
			return m
		end
	end
	return lista[#lista]
end

local function bonoTotal(equipadas: { string }): number
	local total = 0
	for _, id in equipadas do
		local m = porId[id]
		if m then
			total += m.bono
		end
	end
	return total
end

return {
	lista = lista,
	porId = porId,
	rarezas = rarezas,
	pesoTotal = pesoTotal,
	MAX_EQUIPADAS = MAX_EQUIPADAS,
	costeHuevo = costeHuevo,
	sortear = sortear,
	bonoTotal = bonoTotal,
}
