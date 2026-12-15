-- Construye un tramo de carretera con su pueblo al final.
-- Coordenadas: la carretera avanza en +Z desde zInicio; x = 0 es el centro.
local ReplicatedStorage = game:GetService("ReplicatedStorage")

local Shared = ReplicatedStorage:WaitForChild("Shared")
local Config = require(Shared.Config)
local Tema = require(Shared.Tema)
local Pueblos = require(Shared.Pueblos)
local Piezas = require(script.Parent.Piezas)

export type ObjetoCamino = { parte: BasePart, x: number, z: number, activo: boolean }
-- Coche que circula despacio por su carril. Cada cliente lo anima a partir de sus atributos;
-- el servidor solo calcula dónde está para los choques.
export type Coche = { raiz: BasePart, x: number, z0: number, velocidad: number, t0: number, activo: boolean }
export type Tramo = {
	carpeta: Folder,
	obstaculos: { ObjetoCamino },
	monedas: { ObjetoCamino },
	turbos: { ObjetoCamino },
	coches: { Coche },
	zFin: number, -- entrada del pueblo
	parqueZ: number, -- donde aparca la autocaravana
}

local CARRILES = { -13, 0, 13 }

local Tramo = {}

-- Posición Z actual de un coche (calculada, igual que en los clientes).
function Tramo.zCoche(coche: Coche, ahora: number): number
	return coche.z0 + coche.velocidad * (ahora - coche.t0)
end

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

	-- Zonas turbo: flechas de colores que dan velocidad
	local turbos: { ObjetoCamino } = {}
	for i = 1, 3 do
		local z = zPrimero + (zUltimo - zPrimero) * (i / 4) + 25
		local x = CARRILES[rng:NextInteger(1, #CARRILES)]
		local parte = Piezas.parte(carpeta, {
			Name = "Turbo",
			Size = Vector3.new(10, 0.2, 12),
			Position = w(x, 0.6, z),
			Color = Tema.Colores.Turquesa,
			Material = Enum.Material.Neon,
			CanCollide = false,
		})
		local flechas = Piezas.rotulo(parte, Enum.NormalId.Top, "⏫", Tema.Colores.Blanco)
		flechas.Rotation = 180
		table.insert(turbos, { parte = parte, x = x, z = z, activo = true })
	end

	-- Coches lentos que hay que adelantar
	local coches: { Coche } = {}
	local ahora = workspace:GetServerTimeNow()
	for i = 1, 3 do
		local x = CARRILES[rng:NextInteger(1, #CARRILES)]
		local z0 = zInicio + 160 + (i - 1) * 140
		local color = Tema.Arcoiris[rng:NextInteger(1, #Tema.Arcoiris)]
		local raiz = Piezas.parte(carpeta, {
			Name = "Coche",
			Size = Vector3.new(7, 3, 12),
			Position = w(x, 2.5, z0),
			Color = color,
			CanCollide = false,
		})
		local function pieza(props)
			local p = Piezas.parte(carpeta, props)
			p.Anchored = false
			p.CanCollide = false
			p.Massless = true
			local s = Instance.new("WeldConstraint")
			s.Part0 = raiz
			s.Part1 = p
			s.Parent = p
			p.Parent = raiz
		end
		pieza({ Name = "Cabina", Size = Vector3.new(6, 2.5, 6), CFrame = raiz.CFrame * CFrame.new(0, 2.6, -1), Color = Tema.Colores.Blanco })
		pieza({
			Name = "Cristal",
			Size = Vector3.new(5.6, 2, 0.3),
			CFrame = raiz.CFrame * CFrame.new(0, 2.6, 2.1),
			Color = Tema.Colores.Turquesa,
			Material = Enum.Material.Glass,
			Transparency = 0.3,
		})
		for _, rueda in { Vector3.new(-3.6, -1.2, 3.5), Vector3.new(3.6, -1.2, 3.5), Vector3.new(-3.6, -1.2, -3.5), Vector3.new(3.6, -1.2, -3.5) } do
			pieza({
				Name = "Rueda",
				Shape = Enum.PartType.Cylinder,
				Size = Vector3.new(1, 2.4, 2.4),
				CFrame = raiz.CFrame * CFrame.new(rueda),
				Color = Tema.Colores.Oscuro,
			})
		end
		local velocidad = rng:NextNumber(14, 20)
		raiz:SetAttribute("MovilBase", raiz.Position)
		raiz:SetAttribute("MovilVelocidad", velocidad)
		raiz:SetAttribute("MovilInicio", ahora)
		table.insert(coches, { raiz = raiz, x = x, z0 = z0, velocidad = velocidad, t0 = ahora, activo = true })
	end

	carpeta.Parent = padre
	return {
		carpeta = carpeta,
		obstaculos = obstaculos,
		monedas = monedas,
		turbos = turbos,
		coches = coches,
		zFin = zFin,
		parqueZ = parqueZ,
	}
end

return Tramo
