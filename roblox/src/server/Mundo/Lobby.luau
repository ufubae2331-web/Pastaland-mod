-- Plaza del lobby: suelo de colores, cartel gigante y autocaravana de exhibición.
local ReplicatedStorage = game:GetService("ReplicatedStorage")
local Lighting = game:GetService("Lighting")

local Shared = ReplicatedStorage:WaitForChild("Shared")
local Tema = require(Shared.Tema)
local Config = require(Shared.Config)
local Piezas = require(script.Parent.Piezas)
local Autocaravana = require(script.Parent.Autocaravana)

local Lobby = {}

-- Mirando hacia +Z, hacia el cartel del título.
Lobby.SPAWN = CFrame.new(0, 3, -20) * CFrame.Angles(0, math.pi, 0)

function Lobby.iluminar()
	Lighting.ClockTime = 14
	Lighting.Brightness = 3
	Lighting.GlobalShadows = true
	Lighting.OutdoorAmbient = Color3.fromRGB(170, 150, 190)
	Lighting.Ambient = Color3.fromRGB(120, 100, 140)
	local color = Instance.new("ColorCorrectionEffect")
	color.Saturation = 0.3
	color.Contrast = 0.08
	color.Brightness = 0.03
	color.Parent = Lighting
	local brillo = Instance.new("BloomEffect")
	brillo.Intensity = 0.6
	brillo.Size = 30
	brillo.Threshold = 1.6
	brillo.Parent = Lighting
	local atmosfera = Instance.new("Atmosphere")
	atmosfera.Density = 0.25
	atmosfera.Color = Color3.fromRGB(255, 200, 240)
	atmosfera.Decay = Color3.fromRGB(150, 200, 255)
	atmosfera.Haze = 1
	atmosfera.Parent = Lighting
end

function Lobby.construir()
	local carpeta = Instance.new("Folder")
	carpeta.Name = "Lobby"

	-- Suelo a cuadros de colores
	local LADO = 24
	for i = -4, 4 do
		for j = -4, 4 do
			Piezas.parte(carpeta, {
				Name = "Baldosa",
				Size = Vector3.new(LADO, 1, LADO),
				Position = Vector3.new(i * LADO, 0, j * LADO),
				Color = Tema.Arcoiris[((i + j) % #Tema.Arcoiris) + 1]:Lerp(Tema.Colores.Blanco, 0.25),
			})
		end
	end
	-- Muros invisibles en el borde
	local mitad = 4.5 * LADO
	for _, datos in {
		{ Vector3.new(0, 20, mitad), Vector3.new(mitad * 2, 40, 2) },
		{ Vector3.new(0, 20, -mitad), Vector3.new(mitad * 2, 40, 2) },
		{ Vector3.new(mitad, 20, 0), Vector3.new(2, 40, mitad * 2) },
		{ Vector3.new(-mitad, 20, 0), Vector3.new(2, 40, mitad * 2) },
	} do
		Piezas.parte(carpeta, { Name = "Muro", Position = datos[1], Size = datos[2], Transparency = 1 })
	end
	-- Valla de caramelo
	for i = -9, 9 do
		for _, z in { mitad - 1, -mitad + 1 } do
			Piezas.parte(carpeta, {
				Name = "Valla",
				Size = Vector3.new(2, 5, 2),
				Position = Vector3.new(i * 12, 3, z),
				Color = if i % 2 == 0 then Tema.Colores.Rojo else Tema.Colores.Blanco,
			})
		end
	end

	-- Punto de aparición
	local spawn = Instance.new("SpawnLocation")
	spawn.Anchored = true
	spawn.Size = Vector3.new(12, 1, 12)
	spawn.CFrame = Lobby.SPAWN - Vector3.new(0, 2.4, 0)
	spawn.Color = Tema.Colores.Amarillo
	spawn.Material = Enum.Material.Neon
	spawn.Duration = 0
	spawn.Neutral = true
	spawn.Parent = carpeta

	-- Cartel gigante con el nombre del juego
	local cartel = Piezas.parte(carpeta, {
		Name = "CartelTitulo",
		Size = Vector3.new(80, 22, 2),
		Position = Vector3.new(0, 30, 70),
		Color = Tema.Colores.Rosa,
	})
	Piezas.rotulo(cartel, Enum.NormalId.Front, "🍝 " .. Config.NOMBRE_JUEGO .. " 🚐", Tema.Colores.Amarillo)
	for _, x in { -36, 36 } do
		Piezas.parte(carpeta, {
			Name = "PataCartel",
			Size = Vector3.new(3, 20, 3),
			Position = Vector3.new(x, 10, 70),
			Color = Tema.Colores.Morado,
		})
	end

	-- Autocaravana de exhibición
	local muestra = Autocaravana.construir(carpeta, false)
	muestra.modelo:PivotTo(CFrame.new(-55, 0.5, 30) * CFrame.Angles(0, math.rad(35), 0))
	muestra.cartelTexto.Text = "¡ABIERTO!"
	muestra.cartelTexto.BackgroundColor3 = Tema.Colores.Verde
	for _, franja in muestra.toldo do
		franja.Transparency = 0
	end
	muestra.persiana.Transparency = 1
	muestra.persiana.CanCollide = false

	-- Piruletas decorativas
	for i = 1, 10 do
		local angulo = i / 10 * math.pi * 2
		Piezas.piruleta(carpeta, Vector3.new(math.cos(angulo) * 85, 0.5, math.sin(angulo) * 85), Tema.Arcoiris[(i % #Tema.Arcoiris) + 1], 1.3)
	end

	carpeta.Parent = workspace
	return carpeta
end

return Lobby
