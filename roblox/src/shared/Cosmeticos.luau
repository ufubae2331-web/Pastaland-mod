--!strict
-- Pinturas de la autocaravana y gorros de chef. No se pierden al renacer.
local Tema = require(script.Parent.Tema)

export type Pintura = {
	id: string,
	nombre: string,
	emoji: string,
	principal: Color3,
	franja: Color3,
	chasis: Color3,
	neon: boolean?,
	coste: number,
	pase: string?, -- si viene de un pase de juego
}
export type Gorro = {
	id: string,
	nombre: string,
	emoji: string,
	color: Color3,
	coste: number,
}

local C = Tema.Colores

local pinturas: { Pintura } = {
	{ id = "clasica", nombre = "Rosa Clásica", emoji = "🩷", principal = C.Rosa, franja = C.Turquesa, chasis = C.Amarillo, coste = 0 },
	{ id = "menta", nombre = "Helado de Menta", emoji = "🍦", principal = Color3.fromRGB(120, 240, 200), franja = C.Rosa, chasis = C.Blanco, coste = 1000 },
	{ id = "bombero", nombre = "Rojo Bombero", emoji = "🚒", principal = C.Rojo, franja = C.Amarillo, chasis = C.Oscuro, coste = 5000 },
	{ id = "galaxia", nombre = "Galaxia", emoji = "🌌", principal = Color3.fromRGB(60, 30, 130), franja = C.Turquesa, chasis = C.Morado, neon = true, coste = 40000 },
	{ id = "platano", nombre = "Plátano Feliz", emoji = "🍌", principal = C.Amarillo, franja = C.Naranja, chasis = C.Verde, coste = 150000 },
	{ id = "dorada", nombre = "Autocaravana Dorada", emoji = "👑", principal = Color3.fromRGB(255, 200, 40), franja = C.Blanco, chasis = Color3.fromRGB(200, 140, 20), neon = true, coste = 0, pase = "autoDorada" },
}

local gorros: { Gorro } = {
	{ id = "ninguno", nombre = "Sin gorro", emoji = "🙂", color = C.Blanco, coste = 0 },
	{ id = "chef", nombre = "Gorro de Chef", emoji = "👨‍🍳", color = C.Blanco, coste = 0 },
	{ id = "fresa", nombre = "Gorro Fresa", emoji = "🍓", color = C.Rojo, coste = 800 },
	{ id = "arcoiris", nombre = "Gorro Arcoíris", emoji = "🌈", color = C.Morado, coste = 6000 },
	{ id = "corona", nombre = "Corona de Pasta", emoji = "👑", color = C.Amarillo, coste = 60000 },
}

local pinturaPorId: { [string]: Pintura } = {}
for _, p in pinturas do
	pinturaPorId[p.id] = p
end
local gorroPorId: { [string]: Gorro } = {}
for _, g in gorros do
	gorroPorId[g.id] = g
end

return {
	pinturas = pinturas,
	gorros = gorros,
	pinturaPorId = pinturaPorId,
	gorroPorId = gorroPorId,
}
