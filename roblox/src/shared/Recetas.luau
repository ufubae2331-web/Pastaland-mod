--!strict
-- Tipos de pasta y salsas. Se desbloquean con monedas, como una colección.
export type Pasta = {
	id: string,
	nombre: string,
	emoji: string,
	color: Color3,
	precio: number,
	coste: number,
}
-- Extras: se ponen encima después de la salsa. Algunos clientes los piden y pagan más.
export type Extra = {
	id: string,
	nombre: string,
	emoji: string,
	color: Color3,
	multiplicador: number,
	coste: number,
}
export type Salsa = {
	id: string,
	nombre: string,
	emoji: string,
	color: Color3,
	multiplicador: number,
	coste: number,
}

local pastas: { Pasta } = {
	{ id = "espaguetis", nombre = "Espaguetis", emoji = "🍝", color = Color3.fromRGB(255, 221, 120), precio = 10, coste = 0 },
	{ id = "macarrones", nombre = "Macarrones", emoji = "🌀", color = Color3.fromRGB(255, 196, 92), precio = 15, coste = 200 },
	{ id = "lazos", nombre = "Lazos", emoji = "🎀", color = Color3.fromRGB(255, 170, 200), precio = 24, coste = 2000 },
	{ id = "ravioles", nombre = "Ravioles", emoji = "🥟", color = Color3.fromRGB(250, 230, 170), precio = 38, coste = 12000 },
	{ id = "noquis", nombre = "Ñoquis", emoji = "🥔", color = Color3.fromRGB(230, 200, 140), precio = 60, coste = 60000 },
}

local salsas: { Salsa } = {
	{ id = "tomate", nombre = "Tomate", emoji = "🍅", color = Color3.fromRGB(235, 45, 45), multiplicador = 1.0, coste = 0 },
	{ id = "queso", nombre = "Queso", emoji = "🧀", color = Color3.fromRGB(255, 210, 60), multiplicador = 1.25, coste = 600 },
	{ id = "pesto", nombre = "Pesto", emoji = "🌿", color = Color3.fromRGB(70, 190, 60), multiplicador = 1.5, coste = 4000 },
	{ id = "bolonesa", nombre = "Boloñesa", emoji = "🥩", color = Color3.fromRGB(160, 60, 40), multiplicador = 1.9, coste = 25000 },
	{ id = "arcoiris", nombre = "Arcoíris", emoji = "🌈", color = Color3.fromRGB(200, 90, 255), multiplicador = 3.0, coste = 200000 },
}

local extras: { Extra } = {
	{ id = "albondigas", nombre = "Albóndigas", emoji = "🧆", color = Color3.fromRGB(150, 80, 50), multiplicador = 1.4, coste = 1000 },
	{ id = "champinones", nombre = "Champiñones", emoji = "🍄", color = Color3.fromRGB(230, 210, 190), multiplicador = 1.6, coste = 8000 },
	{ id = "gambas", nombre = "Gambas", emoji = "🍤", color = Color3.fromRGB(255, 150, 110), multiplicador = 2.0, coste = 50000 },
}
local extraPorId: { [string]: Extra } = {}
for _, e in extras do
	extraPorId[e.id] = e
end

local pastaPorId: { [string]: Pasta } = {}
for _, p in pastas do
	pastaPorId[p.id] = p
end
local salsaPorId: { [string]: Salsa } = {}
for _, s in salsas do
	salsaPorId[s.id] = s
end

return {
	pastas = pastas,
	salsas = salsas,
	extras = extras,
	pastaPorId = pastaPorId,
	salsaPorId = salsaPorId,
	extraPorId = extraPorId,
}
