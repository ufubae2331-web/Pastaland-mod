-- Construye un tramo de carretera con su pueblo al final.
-- Coordenadas: la carretera avanza en +Z desde zInicio; x = 0 es el centro.
local ReplicatedStorage = game:GetService("ReplicatedStorage")

local Shared = ReplicatedStorage:WaitForChild("Shared")
local Config = require(Shared.Config)
local Tema = require(Shared.Tema)
local Pueblos = require(Shared.Pueblos)
local Piezas = require(script.Parent.Piezas)

export type ObjetoCamino = { parte: BasePart, x: number, z: number, activo: boolean }
export type Tramo = {
	carpeta: Folder,
	obstaculos: { ObjetoCamino },
	monedas: { ObjetoCamino },
	zFin: number, -- entrada del pueblo
	parqueZ: number, -- donde aparca la autocaravana
}

local CARRILES = { -13, 0, 13 }

local Tramo = {}

function Tramo.construir(padre: Instance, origen: Vector3, zInicio: number, puebloId: string, rng: Random): Tramo
	local pueblo = Pueblos.porId[puebloId] or Pueblos.porId[Pueblos.inicial]
	local carpeta = Instance.new("Folder")
	carpeta.Name = "Tramo_" .. pueblo.id
	local largo = Config.LARGO_TRAMO
	local ancho = Config.ANCHO_CARRETERA
	local zFin = zInicio + largo
	local parqueZ = zFin + 45

	local function w(x: number, y: number, z: number): Vector3
		return origen + Vector3.new(x, y, z)
	end

	-- Hierba a los lados y carretera (un poco más largas para que no queden huecos)
	local zDesde, zHasta = zInicio - 40, zFin + 130
	local largoTotal = zHasta - zDesde
	local zCentro = (zDesde + zHasta) / 2
	Piezas.parte(carpeta, {
		Name = "Campo",
		Size = Vector3.new(420, 1, largoTotal),
		Position = w(0, -0.1, zCentro),
		Color = pueblo.suelo,
		Material = Enum.Material.Grass,
	})
	Piezas.parte(carpeta, {
		Name = "Carretera",
		Size = Vector3.new(ancho, 1, zFin + 10 - zDesde),
		Position = w(0, 0, (zDesde + zFin + 10) / 2),
		Color = pueblo.carretera,
		Material = Enum.Material.Asphalt,
	})
	for _, x in { -ancho / 2 - 1, ancho / 2 + 1 } do
		Piezas.parte(carpeta, {
			Name = "Bordillo",
			Size = Vector3.new(2, 1.2, zFin + 10 - zDesde),
			Position = w(x, 0.1, (zDesde + zFin + 10) / 2),
			Color = Tema.Colores.Blanco,
		})
	end
	-- Líneas discontinuas entre carriles
	for z = zDesde + 5, zFin, 18 do
		for _, x in { -6.5, 6.5 } do
			Piezas.parte(carpeta, {
				Name = "Linea",
				Size = Vector3.new(0.8, 0.1, 9),
				Position = w(x, 0.55, z),
				Color = Tema.Colores.Amarillo,
				CanCollide = false,
			})
		end
	end

	-- Piruletas y flores a los lados del camino
	for z = zDesde + 20, zFin - 20, 34 do
		for _, lado in { -1, 1 } do
			local x = lado * rng:NextNumber(ancho / 2 + 12, 120)
			Piezas.piruleta(carpeta, w(x, 0.4, z + rng:NextNumber(-10, 10)), Tema.Arcoiris[rng:NextInteger(1, #Tema.Arcoiris)], rng:NextNumber(0.8, 1.6))
		end
	end

	-- Arco de bienvenida
	local yArco = 30
	for _, x in { -ancho / 2 - 4, ancho / 2 + 4 } do
		Piezas.parte(carpeta, {
			Name = "PilarArco",
			Size = Vector3.new(4, yArco, 4),
			Position = w(x, yArco / 2, zFin - 15),
			Color = pueblo.decoracion,
		})
	end
	local viga = Piezas.parte(carpeta, {
		Name = "CartelArco",
		Size = Vector3.new(ancho + 14, 8, 2),
		Position = w(0, yArco, zFin - 15),
		Color = pueblo.casas[1],
	})
	Piezas.rotulo(viga, Enum.NormalId.Front, `{pueblo.emoji} {pueblo.nombre}`, Tema.Colores.Blanco)
	Piezas.rotulo(viga, Enum.NormalId.Back, `{pueblo.emoji} {pueblo.nombre}`, Tema.Colores.Blanco)

	-- Plaza del pueblo
	Piezas.parte(carpeta, {
		Name = "Plaza",
		Size = Vector3.new(160, 1, 120),
		Position = w(0, 0.02, zFin + 60),
		Color = pueblo.suelo:Lerp(Tema.Colores.Blanco, 0.45),
		Material = Enum.Material.Pebble,
	})
	-- Casas alrededor
	local function casa(x: number, z: number, giro: number)
		local color = pueblo.casas[rng:NextInteger(1, #pueblo.casas)]
		local altura = rng:NextNumber(14, 26)
		local cuerpo = Piezas.parte(carpeta, {
			Name = "Casa",
			Size = Vector3.new(18, altura, 18),
			CFrame = CFrame.new(w(x, altura / 2, z)) * CFrame.Angles(0, giro, 0),
			Color = color,
		})
		local tejado = Tema.Arcoiris[rng:NextInteger(1, #Tema.Arcoiris)]
		for _, lado in { 1, -1 } do
			Piezas.cuna(carpeta, {
				Name = "Tejado",
				Size = Vector3.new(19, 7, 9.5),
				CFrame = cuerpo.CFrame * CFrame.new(0, altura / 2 + 3.5, lado * 4.75) * CFrame.Angles(0, if lado == 1 then math.pi else 0, 0),
				Color = tejado,
			})
		end
		local puerta = Piezas.parte(carpeta, {
			Name = "Puerta",
			Size = Vector3.new(4, 7, 0.4),
			CFrame = cuerpo.CFrame * CFrame.new(0, -altura / 2 + 3.5, -9.1),
			Color = Tema.Colores.Oscuro,
		})
		puerta.CanCollide = false
		for _, dx in { -5, 5 } do
			Piezas.parte(carpeta, {
				Name = "Ventana",
				Size = Vector3.new(3.5, 3.5, 0.3),
				CFrame = cuerpo.CFrame * CFrame.new(dx, altura / 2 - 4, -9.1),
				Color = Tema.Colores.Amarillo,
				Material = Enum.Material.Neon,
			})
		end
	end
	for i = 0, 4 do
		casa(-55, zFin + 10 + i * 24, -math.pi / 2)
		casa(95, zFin + 10 + i * 24, math.pi / 2)
	end
	for i = 0, 4 do
		casa(-40 + i * 32, zFin + 118, 0)
	end
	-- Fuente de la plaza
	Piezas.parte(carpeta, {
		Name = "Fuente",
		Shape = Enum.PartType.Cylinder,
		Size = Vector3.new(3, 16, 16),
		CFrame = CFrame.new(w(-28, 1.5, zFin + 95)) * CFrame.Angles(0, 0, math.pi / 2),
		Color = pueblo.decoracion,
	})
	Piezas.parte(carpeta, {
		Name = "Agua",
		Shape = Enum.PartType.Cylinder,
		Size = Vector3.new(0.4, 14, 14),
		CFrame = CFrame.new(w(-28, 3, zFin + 95)) * CFrame.Angles(0, 0, math.pi / 2),
		Color = Tema.Colores.Turquesa,
		Material = Enum.Material.Glass,
		Transparency = 0.3,
	})

	-- Obstáculos y monedas en la carretera
	local obstaculos: { ObjetoCamino } = {}
	local monedas: { ObjetoCamino } = {}
	local zPrimero, zUltimo = zInicio + 100, zFin - 90
	for i = 1, Config.OBSTACULOS_CAMINO do
		local z = zPrimero + (zUltimo - zPrimero) * (i - 0.5) / Config.OBSTACULOS_CAMINO + rng:NextNumber(-10, 10)
		local x = CARRILES[rng:NextInteger(1, #CARRILES)]
		local parte: BasePart
		if rng:NextNumber() < 0.5 then
			parte = Piezas.parte(carpeta, {
				Name = "Cono",
				Size = Vector3.new(3, 5, 3),
				Position = w(x, 3, z),
				Color = Tema.Colores.Naranja,
			})
			Piezas.parte(carpeta, {
				Name = "RayaCono",
				Size = Vector3.new(3.1, 1, 3.1),
				Position = w(x, 3.5, z),
				Color = Tema.Colores.Blanco,
				CanCollide = false,
			}).Parent = parte
		else
			parte = Piezas.parte(carpeta, {
				Name = "Caja",
				Size = Vector3.new(5, 5, 5),
				Position = w(x, 3, z),
				Color = Color3.fromRGB(190, 130, 70),
				Material = Enum.Material.WoodPlanks,
			})
		end
		parte.CanCollide = false
		table.insert(obstaculos, { parte = parte, x = x, z = z, activo = true })
	end
	for i = 1, Config.MONEDAS_CAMINO do
		local z = zPrimero + (zUltimo - zPrimero) * (i - 1) / math.max(1, Config.MONEDAS_CAMINO - 1) + 9
		local x = CARRILES[rng:NextInteger(1, #CARRILES)]
		local choca = false
		for _, o in obstaculos do
			if o.x == x and math.abs(o.z - z) < 14 then
				choca = true
			end
		end
		if not choca then
			local parte = Piezas.parte(carpeta, {
				Name = "Moneda",
				Shape = Enum.PartType.Cylinder,
				Size = Vector3.new(0.8, 4, 4),
				CFrame = CFrame.new(w(x, 4, z)) * CFrame.Angles(0, math.pi / 2, 0),
				Color = Tema.Colores.Amarillo,
				Material = Enum.Material.Neon,
				CanCollide = false,
			})
			local brillo = Instance.new("Sparkles")
			brillo.SparkleColor = Tema.Colores.Amarillo
			brillo.Parent = parte
			table.insert(monedas, { parte = parte, x = x, z = z, activo = true })
		end
	end

	carpeta.Parent = padre
	return {
		carpeta = carpeta,
		obstaculos = obstaculos,
		monedas = monedas,
		zFin = zFin,
		parqueZ = parqueZ,
	}
end

return Tramo
