--!strict
-- Destinos de la autocaravana. Cada pueblo nuevo paga más.
export type Pueblo = {
	id: string,
	nombre: string,
	emoji: string,
	multiplicador: number,
	coste: number,
	suelo: Color3,
	carretera: Color3,
	casas: { Color3 },
	decoracion: Color3,
}

local lista: { Pueblo } = {
	{
		id = "arcoiris",
		nombre = "Pueblito Arcoíris",
		emoji = "🌈",
		multiplicador = 1,
		coste = 0,
		suelo = Color3.fromRGB(110, 220, 90),
		carretera = Color3.fromRGB(90, 90, 120),
		casas = { Color3.fromRGB(255, 90, 90), Color3.fromRGB(255, 200, 60), Color3.fromRGB(80, 170, 255) },
		decoracion = Color3.fromRGB(255, 120, 200),
	},
	{
		id = "playa",
		nombre = "Playa Caramelo",
		emoji = "🏖️",
		multiplicador = 2.5,
		coste = 1500,
		suelo = Color3.fromRGB(255, 225, 150),
		carretera = Color3.fromRGB(120, 100, 130),
		casas = { Color3.fromRGB(60, 220, 230), Color3.fromRGB(255, 130, 180), Color3.fromRGB(255, 255, 255) },
		decoracion = Color3.fromRGB(30, 200, 255),
	},
	{
		id = "gominola",
		nombre = "Bosque Gominola",
		emoji = "🍬",
		multiplicador = 6,
		coste = 20000,
		suelo = Color3.fromRGB(190, 120, 255),
		carretera = Color3.fromRGB(80, 50, 110),
		casas = { Color3.fromRGB(255, 80, 160), Color3.fromRGB(120, 255, 120), Color3.fromRGB(255, 240, 90) },
		decoracion = Color3.fromRGB(255, 255, 255),
	},
	{
		id = "nata",
		nombre = "Montaña de Nata",
		emoji = "🍦",
		multiplicador = 15,
		coste = 150000,
		suelo = Color3.fromRGB(245, 250, 255),
		carretera = Color3.fromRGB(120, 140, 190),
		casas = { Color3.fromRGB(150, 200, 255), Color3.fromRGB(255, 180, 210), Color3.fromRGB(190, 160, 255) },
		decoracion = Color3.fromRGB(110, 230, 255),
	},
	{
		id = "neon",
		nombre = "Ciudad Neón",
		emoji = "🌃",
		multiplicador = 40,
		coste = 1200000,
		suelo = Color3.fromRGB(50, 30, 90),
		carretera = Color3.fromRGB(25, 15, 45),
		casas = { Color3.fromRGB(255, 0, 200), Color3.fromRGB(0, 240, 255), Color3.fromRGB(255, 240, 0) },
		decoracion = Color3.fromRGB(0, 255, 140),
	},
	{
		id = "volcan",
		nombre = "Volcán Picante",
		emoji = "🌋",
		multiplicador = 110,
		coste = 10000000,
		suelo = Color3.fromRGB(120, 40, 30),
		carretera = Color3.fromRGB(40, 20, 20),
		casas = { Color3.fromRGB(255, 120, 0), Color3.fromRGB(255, 220, 40), Color3.fromRGB(255, 60, 60) },
		decoracion = Color3.fromRGB(255, 150, 0),
	},
}

local porId: { [string]: Pueblo } = {}
for i, p in lista do
	porId[p.id] = p
end

return {
	lista = lista,
	porId = porId,
	inicial = "arcoiris",
}
