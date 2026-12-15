-- Construye la autocaravana-restaurante. Todo en coordenadas locales: el origen es el
-- centro del suelo debajo de las ruedas y el frente mira hacia +Z.
-- La ventanilla de servicio está en el lado +X.
local ReplicatedStorage = game:GetService("ReplicatedStorage")

local Shared = ReplicatedStorage:WaitForChild("Shared")
local Tema = require(Shared.Tema)
local Recetas = require(Shared.Recetas)
local Cosmeticos = require(Shared.Cosmeticos)
local Piezas = require(script.Parent.Piezas)

local C = Tema.Colores
local SUELO = 4 -- altura del piso interior
local TECHO = 16

export type Autocaravana = {
	modelo: Model,
	asientoConductor: Seat,
	asientos: { Seat },
	letreroPiloto: TextLabel,
	persiana: Part,
	persianaLocal: CFrame,
	toldo: { Part },
	mesasPila: Part,
	fogon: Part,
	fuego: Fire,
	cartel: Part,
	cartelTexto: TextLabel,
	escape: Smoke,
	vapor: Smoke?,
	cajas: { [string]: Part },
	salsas: { [string]: Part },
	extras: { [string]: Part },
	olla: Part,
	ollaTexto: TextLabel,
	mostrador: Part,
	basura: Part,
	puestosCola: { CFrame }, -- locales: donde esperan los clientes
	salida: CFrame, -- local: donde se baja la gente
}

local Autocaravana = {}

function Autocaravana.construir(padre: Instance, conCocina: boolean?): Autocaravana
	local m = Instance.new("Model")
	m.Name = "Autocaravana"

	local function p(props)
		local parte = Piezas.parte(m, props)
		-- Qué color de la pintura lleva cada parte (ver Autocaravana.pintar)
		if props.Color == C.Rosa then
			parte:SetAttribute("Pintura", "principal")
		elseif props.Name == "Franja" and props.Color == C.Turquesa then
			parte:SetAttribute("Pintura", "franja")
		elseif props.Name == "Chasis" then
			parte:SetAttribute("Pintura", "chasis")
		end
		return parte
	end
	local function en(x, y, z)
		return CFrame.new(x, y, z)
	end

	-- Chasis y ruedas
	p({ Name = "Chasis", Size = Vector3.new(16, 1, 38), CFrame = en(0, SUELO - 0.5, 0), Color = C.Amarillo })
	for _, z in { -12, 12 } do
		for _, x in { -7.6, 7.6 } do
			p({
				Name = "Rueda",
				Shape = Enum.PartType.Cylinder,
				Size = Vector3.new(2, 4, 4),
				CFrame = en(x, 2, z),
				Color = C.Oscuro,
				CanCollide = false,
			})
			p({
				Name = "Tapacubos",
				Shape = Enum.PartType.Cylinder,
				Size = Vector3.new(2.2, 2, 2),
				CFrame = en(x, 2, z),
				Color = C.Amarillo,
				Material = Enum.Material.Neon,
				CanCollide = false,
			})
		end
	end

	-- Paredes. Lado -X entero; lado +X con la ventanilla de servicio (z -14..2, y 7.5..14).
	local alto = TECHO - SUELO
	local yMedio = SUELO + alto / 2
	local izq = p({ Name = "ParedIzq", Size = Vector3.new(1, alto, 38), CFrame = en(-7.5, yMedio, 0), Color = C.Rosa })
	p({ Name = "ParedDerAtras", Size = Vector3.new(1, alto, 4), CFrame = en(7.5, yMedio, -17), Color = C.Rosa })
	local derDelante =
		p({ Name = "ParedDerDelante", Size = Vector3.new(1, alto, 17), CFrame = en(7.5, yMedio, 10.5), Color = C.Rosa })
	p({ Name = "BajoVentana", Size = Vector3.new(1, 3.5, 16), CFrame = en(7.5, SUELO + 1.75, -6), Color = C.Rosa })
	p({ Name = "SobreVentana", Size = Vector3.new(1, 2, 16), CFrame = en(7.5, TECHO - 1, -6), Color = C.Rosa })
	-- Franjas decorativas
	for _, x in { -8.05, 8.05 } do
		p({ Name = "Franja", Size = Vector3.new(0.2, 1.2, 38), CFrame = en(x, SUELO + 0.8, 0), Color = C.Turquesa, CanCollide = false })
		p({ Name = "Franja", Size = Vector3.new(0.2, 0.8, 38), CFrame = en(x, TECHO - 0.4, 0), Color = C.Amarillo, CanCollide = false })
	end
	-- Pared trasera con puerta (hueco x -2.5..2.5)
	p({ Name = "Trasera", Size = Vector3.new(5, alto, 1), CFrame = en(-5, yMedio, -18.5), Color = C.Rosa })
	p({ Name = "Trasera", Size = Vector3.new(5, alto, 1), CFrame = en(5, yMedio, -18.5), Color = C.Rosa })
	p({ Name = "SobrePuerta", Size = Vector3.new(5, 2, 1), CFrame = en(0, TECHO - 1, -18.5), Color = C.Rosa })
	-- Rampa de entrada
	local largoRampa = 8
	local rampa = Piezas.cuna(m, {
		Name = "Rampa",
		Size = Vector3.new(5, SUELO, largoRampa),
		CFrame = en(0, SUELO / 2, -19 - largoRampa / 2), -- la parte alta de la cuña queda en +Z, junto a la puerta
		Color = C.Amarillo,
	})
	rampa.Material = Enum.Material.DiamondPlate
	-- Frente con parabrisas
	p({ Name = "Frente", Size = Vector3.new(16, 4, 1), CFrame = en(0, SUELO + 2, 18.5), Color = C.Rosa })
	p({
		Name = "Parabrisas",
		Size = Vector3.new(15, 7, 0.4),
		CFrame = en(0, SUELO + 7.5, 18.6),
		Color = C.Turquesa,
		Material = Enum.Material.Glass,
		Transparency = 0.6,
	})
	p({ Name = "SobreParabrisas", Size = Vector3.new(16, 1, 1), CFrame = en(0, TECHO - 0.5, 18.5), Color = C.Rosa })
	for _, x in { -5, 5 } do
		p({
			Name = "Faro",
			Shape = Enum.PartType.Cylinder,
			Size = Vector3.new(0.6, 2.4, 2.4),
			CFrame = en(x, SUELO + 1.5, 19.1) * CFrame.Angles(0, math.pi / 2, 0),
			Color = C.Amarillo,
			Material = Enum.Material.Neon,
		})
	end
	-- Techo y suelo
	local techo = p({ Name = "Techo", Size = Vector3.new(17, 1, 39), CFrame = en(0, TECHO + 0.5, 0), Color = C.Blanco })
	p({ Name = "Suelo", Size = Vector3.new(14, 0.2, 36), CFrame = en(0, SUELO + 0.1, 0), Color = C.Crema, Material = Enum.Material.Wood })
	-- Pasta gigante decorativa en el techo
	p({
		Name = "PlatoTecho",
		Shape = Enum.PartType.Cylinder,
		Size = Vector3.new(1, 10, 10),
		CFrame = en(0, TECHO + 1.5, 6) * CFrame.Angles(0, 0, math.pi / 2),
		Color = C.Blanco,
	})
	p({
		Name = "PastaTecho",
		Shape = Enum.PartType.Ball,
		Size = Vector3.new(6, 6, 6),
		CFrame = en(0, TECHO + 2.6, 6),
		Color = Color3.fromRGB(255, 221, 120),
	})
	p({ Name = "Albondiga", Shape = Enum.PartType.Ball, Size = Vector3.new(3, 3, 3), CFrame = en(0, TECHO + 5.8, 6), Color = C.Rojo })

	-- Nombre pintado en los costados
	Piezas.rotulo(izq, Enum.NormalId.Left, "🍝 PASTA SOBRE RUEDAS", C.Amarillo)
	Piezas.rotulo(derDelante, Enum.NormalId.Right, "🍝 PASTA\nSOBRE RUEDAS", C.Amarillo)
	Piezas.rotulo(techo, Enum.NormalId.Top, "🍝", C.Amarillo)

	-- Cabina: conductor y pasajeros
	local asientoConductor = Instance.new("Seat")
	asientoConductor.Name = "AsientoConductor"
	asientoConductor.Anchored = true
	asientoConductor.Size = Vector3.new(3, 1, 3)
	asientoConductor.CFrame = en(-4, SUELO + 0.7, 14)
	asientoConductor.Color = C.Rojo
	asientoConductor.Parent = m
	p({ Name = "Volante", Shape = Enum.PartType.Cylinder, Size = Vector3.new(0.4, 2.6, 2.6),
		CFrame = en(-4, SUELO + 4, 16.4) * CFrame.Angles(0, math.pi / 2, 0) * CFrame.Angles(0, 0, math.rad(60)),
		Color = C.Oscuro, CanCollide = false })
	p({ Name = "Salpicadero", Size = Vector3.new(14, 3, 2), CFrame = en(0, SUELO + 1.5, 17.2), Color = C.Morado })
	local letreroPiloto = Piezas.flotante(asientoConductor, "", 8, 2, 6)

	local asientos = {}
	for i, pos in { Vector3.new(4, 0, 14), Vector3.new(-4.5, 0, 9.5), Vector3.new(0, 0, 9.5), Vector3.new(4.5, 0, 9.5) } do
		local s = Instance.new("Seat")
		s.Name = "Asiento" .. i
		s.Anchored = true
		s.Size = Vector3.new(3, 1, 3)
		s.CFrame = en(pos.X, SUELO + 0.7, pos.Z)
		s.Color = C.Turquesa
		s.Parent = m
		table.insert(asientos, s)
	end

	-- Ventanilla de servicio: mostrador interior y persiana
	local mostrador = p({
		Name = "Mostrador",
		Size = Vector3.new(3, 0.6, 16),
		CFrame = en(7.5, SUELO + 3.8, -6),
		Color = C.Amarillo,
	})
	local persianaLocal = en(8.2, SUELO + 7, -6)
	local persiana = p({
		Name = "Persiana",
		Size = Vector3.new(0.4, 6.6, 16),
		CFrame = persianaLocal,
		Color = C.Naranja,
		Material = Enum.Material.CorrodedMetal,
	})

	-- Toldo a rayas (oculto hasta montarlo)
	local toldo = {}
	for i = 0, 5 do
		local franja = p({
			Name = "Toldo",
			Size = Vector3.new(8, 0.4, 3),
			CFrame = en(12, TECHO - 1.2, -14.5 + i * 3 + 1.5) * CFrame.Angles(0, 0, math.rad(-12)),
			Color = if i % 2 == 0 then C.Rojo else C.Blanco,
			Transparency = 1,
			CanCollide = false,
		})
		table.insert(toldo, franja)
	end

	-- Mesas plegadas atrás (tarea "Sacar las mesas")
	local mesasPila = p({
		Name = "MesasPlegadas",
		Size = Vector3.new(5, 4, 1.5),
		CFrame = en(-5, 3, -20),
		Color = C.Turquesa,
	})
	Piezas.flotante(mesasPila, "🪑", 3, 3, 3.5)

	-- Cartel de abierto/cerrado en el lateral delantero
	local cartel = p({
		Name = "Cartel",
		Size = Vector3.new(0.4, 3, 7),
		CFrame = en(8.4, SUELO + 6, 9),
		Color = C.Blanco,
	})
	local cartelTexto = Piezas.rotulo(cartel, Enum.NormalId.Right, "CERRADO", C.Blanco, C.Rojo)

	-- Tubo de escape con humo (se enciende al viajar)
	local tubo = p({
		Name = "TuboEscape",
		Shape = Enum.PartType.Cylinder,
		Size = Vector3.new(3, 1, 1),
		CFrame = en(5.5, 2.6, -19.5) * CFrame.Angles(0, math.pi / 2, 0),
		Color = C.Gris,
		Material = Enum.Material.Metal,
		CanCollide = false,
	})
	local escape = Instance.new("Smoke")
	escape.Color = Color3.fromRGB(230, 230, 240)
	escape.Size = 2
	escape.RiseVelocity = 3
	escape.Opacity = 0.25
	escape.Enabled = false
	escape.Parent = tubo

	local resultado: Autocaravana = {
		modelo = m,
		asientoConductor = asientoConductor,
		asientos = asientos,
		letreroPiloto = letreroPiloto,
		persiana = persiana,
		persianaLocal = persianaLocal,
		toldo = toldo,
		mesasPila = mesasPila,
		fogon = nil :: any,
		fuego = nil :: any,
		cartel = cartel,
		cartelTexto = cartelTexto,
		escape = escape,
		vapor = nil,
		cajas = {},
		salsas = {},
		extras = {},
		olla = nil :: any,
		ollaTexto = nil :: any,
		mostrador = mostrador,
		basura = nil :: any,
		puestosCola = {},
		salida = en(0, 0.5, -30),
	}

	for i, z in { -11.5, -7.5, -3.5, 0.5 } do
		table.insert(resultado.puestosCola, en(11.5, 0, z) * CFrame.Angles(0, math.pi / 2, 0))
	end

	if conCocina ~= false then
		-- Cajas de pasta contra la pared izquierda
		for i, pasta in Recetas.pastas do
			local caja = p({
				Name = "Caja_" .. pasta.id,
				Size = Vector3.new(2.6, 3, 2.6),
				CFrame = en(-6.2, SUELO + 1.5, -16 + (i - 1) * 3),
				Color = pasta.color,
				Material = Enum.Material.Wood,
			})
			Piezas.flotante(caja, pasta.emoji, 2.4, 2.4, 3)
			resultado.cajas[pasta.id] = caja
		end
		-- Fogón y olla
		local fogon = p({ Name = "Fogon", Size = Vector3.new(3.4, 3, 5), CFrame = en(-5.8, SUELO + 1.5, 0.5), Color = C.Gris, Material = Enum.Material.Metal })
		local olla = p({
			Name = "Olla",
			Shape = Enum.PartType.Cylinder,
			Size = Vector3.new(2.6, 3.4, 3.4),
			CFrame = en(-5.8, SUELO + 4.3, 0.5) * CFrame.Angles(0, 0, math.pi / 2),
			Color = C.Azul,
			Material = Enum.Material.Metal,
		})
		local fuego = Instance.new("Fire")
		fuego.Size = 4
		fuego.Heat = 6
		fuego.Color = C.Naranja
		fuego.SecondaryColor = C.Amarillo
		fuego.Enabled = false
		fuego.Parent = fogon
		resultado.fogon = fogon
		resultado.fuego = fuego
		resultado.olla = olla
		resultado.ollaTexto = Piezas.flotante(olla, "🍲", 7, 2, 3.5)
		local vapor = Instance.new("Smoke")
		vapor.Color = Color3.new(1, 1, 1)
		vapor.Size = 1.5
		vapor.RiseVelocity = 4
		vapor.Opacity = 0.35
		vapor.Enabled = false
		vapor.Parent = olla
		resultado.vapor = vapor
		-- Isla de salsas
		p({ Name = "Isla", Size = Vector3.new(2.4, 3, 15), CFrame = en(0.6, SUELO + 1.5, -6), Color = C.Morado })
		for i, salsa in Recetas.salsas do
			local bote = p({
				Name = "Salsa_" .. salsa.id,
				Shape = Enum.PartType.Cylinder,
				Size = Vector3.new(2.2, 1.6, 1.6),
				CFrame = en(0.6, SUELO + 4.1, -12 + (i - 1) * 3) * CFrame.Angles(0, 0, math.pi / 2),
				Color = salsa.color,
			})
			Piezas.flotante(bote, salsa.emoji, 2, 2, 2.2)
			resultado.salsas[salsa.id] = bote
		end
		-- Isla de extras (entre las salsas y la cabina)
		p({ Name = "IslaExtras", Size = Vector3.new(2.4, 3, 6.5), CFrame = en(0.6, SUELO + 1.5, 5), Color = C.Naranja })
		for i, extra in Recetas.extras do
			local cuenco = p({
				Name = "Extra_" .. extra.id,
				Shape = Enum.PartType.Cylinder,
				Size = Vector3.new(1, 1.8, 1.8),
				CFrame = en(0.6, SUELO + 3.5, 3 + (i - 1) * 2) * CFrame.Angles(0, 0, math.pi / 2),
				Color = extra.color,
			})
			Piezas.flotante(cuenco, extra.emoji, 1.8, 1.8, 1.8)
			resultado.extras[extra.id] = cuenco
		end
		-- Basura
		local basura = p({
			Name = "Basura",
			Shape = Enum.PartType.Cylinder,
			Size = Vector3.new(2.6, 2.2, 2.2),
			CFrame = en(-6, SUELO + 1.3, 5.2) * CFrame.Angles(0, 0, math.pi / 2),
			Color = C.Verde,
		})
		Piezas.flotante(basura, "🗑️", 2, 2, 2.4)
		resultado.basura = basura
	end

	m.WorldPivot = CFrame.new()
	m.Parent = padre
	return resultado
end

-- Cambia los colores según la pintura elegida.
function Autocaravana.pintar(auto: Autocaravana, pinturaId: string)
	local pintura = Cosmeticos.pinturaPorId[pinturaId] or Cosmeticos.pinturaPorId.clasica
	for _, parte in auto.modelo:GetDescendants() do
		if parte:IsA("BasePart") then
			local zona = parte:GetAttribute("Pintura")
			if zona == "principal" then
				parte.Color = pintura.principal
				parte.Material = if pintura.neon then Enum.Material.Glass else Enum.Material.SmoothPlastic
			elseif zona == "franja" then
				parte.Color = pintura.franja
				parte.Material = if pintura.neon then Enum.Material.Neon else Enum.Material.SmoothPlastic
			elseif zona == "chasis" then
				parte.Color = pintura.chasis
			end
		end
	end
end

return Autocaravana
