--!strict
-- Paleta y tipografía: colores saturados y alegres pensados para niños.
local Tema = {
	Fuente = Enum.Font.FredokaOne,
	Colores = {
		Rosa = Color3.fromRGB(255, 72, 170),
		Amarillo = Color3.fromRGB(255, 214, 51),
		Naranja = Color3.fromRGB(255, 140, 26),
		Rojo = Color3.fromRGB(255, 61, 87),
		Lima = Color3.fromRGB(122, 232, 52),
		Verde = Color3.fromRGB(38, 201, 110),
		Turquesa = Color3.fromRGB(34, 214, 214),
		Azul = Color3.fromRGB(56, 132, 255),
		Morado = Color3.fromRGB(150, 82, 255),
		Blanco = Color3.fromRGB(255, 255, 255),
		Crema = Color3.fromRGB(255, 246, 225),
		Oscuro = Color3.fromRGB(46, 22, 74),
		Gris = Color3.fromRGB(140, 130, 160),
	},
}

Tema.Arcoiris = {
	Tema.Colores.Rojo,
	Tema.Colores.Naranja,
	Tema.Colores.Amarillo,
	Tema.Colores.Lima,
	Tema.Colores.Turquesa,
	Tema.Colores.Azul,
	Tema.Colores.Morado,
	Tema.Colores.Rosa,
}

function Tema.colorAleatorio(): Color3
	return Tema.Arcoiris[math.random(1, #Tema.Arcoiris)]
end

return Tema
