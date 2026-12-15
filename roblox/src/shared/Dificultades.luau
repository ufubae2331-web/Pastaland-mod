--!strict
local Tema = require(script.Parent.Tema)

export type Dificultad = {
	id: string,
	nombre: string,
	emoji: string,
	descripcion: string,
	color: Color3,
	paciencia: number, -- multiplicador de la paciencia de los clientes
	recompensa: number, -- multiplicador de monedas
	clientes: number, -- multiplicador del ritmo de llegada
	choquesDuelen: boolean, -- chocar en la carretera hace perder masa fresca
	pastaSePasa: boolean, -- la pasta olvidada en la olla se pasa
}

local lista: { Dificultad } = {
	{
		id = "facil",
		nombre = "Fácil",
		emoji = "🐣",
		descripcion = "Clientes muy pacientes. ¡Ideal para aprender!",
		color = Tema.Colores.Lima,
		paciencia = 1.7,
		recompensa = 0.8,
		clientes = 0.8,
		choquesDuelen = false,
		pastaSePasa = false,
	},
	{
		id = "normal",
		nombre = "Normal",
		emoji = "🍝",
		descripcion = "La aventura clásica de la autocaravana.",
		color = Tema.Colores.Azul,
		paciencia = 1.0,
		recompensa = 1.0,
		clientes = 1.0,
		choquesDuelen = false,
		pastaSePasa = false,
	},
	{
		id = "dificil",
		nombre = "Difícil",
		emoji = "🔥",
		descripcion = "Clientes con prisa y choques que cuestan. ×1.5 monedas",
		color = Tema.Colores.Naranja,
		paciencia = 0.7,
		recompensa = 1.5,
		clientes = 1.2,
		choquesDuelen = true,
		pastaSePasa = false,
	},
	{
		id = "loco",
		nombre = "Chef Loco",
		emoji = "🤪",
		descripcion = "¡Caos total! La pasta se pasa si la olvidas. ×2.2 monedas",
		color = Tema.Colores.Rosa,
		paciencia = 0.5,
		recompensa = 2.2,
		clientes = 1.45,
		choquesDuelen = true,
		pastaSePasa = true,
	},
}

local porId: { [string]: Dificultad } = {}
for _, d in lista do
	porId[d.id] = d
end

return {
	lista = lista,
	porId = porId,
	porDefecto = "normal",
}
