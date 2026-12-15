-- Aspecto del personaje: gorro de chef y mascotas equipadas (las dibuja cada cliente).
local Players = game:GetService("Players")
local ReplicatedStorage = game:GetService("ReplicatedStorage")

local Shared = ReplicatedStorage:WaitForChild("Shared")
local Cosmeticos = require(Shared.Cosmeticos)
local Tema = require(Shared.Tema)
local Datos = require(script.Parent.Datos)

local Personaje = {}

local function pegar(cabeza: BasePart, parte: BasePart, desplazamiento: CFrame)
	parte.Anchored = false
	parte.CanCollide = false
	parte.CanQuery = false
	parte.Massless = true
	parte.CFrame = cabeza.CFrame * desplazamiento
	local s = Instance.new("WeldConstraint")
	s.Part0 = cabeza
	s.Part1 = parte
	s.Parent = parte
end

local function ponerGorro(personaje: Model, gorroId: string)
	local viejo = personaje:FindFirstChild("GorroPasta")
	if viejo then
		viejo:Destroy()
	end
	local cabeza = personaje:FindFirstChild("Head") :: BasePart?
	local gorro = Cosmeticos.gorroPorId[gorroId]
	if not cabeza or not gorro or gorroId == "ninguno" then
		return
	end
	local modelo = Instance.new("Model")
	modelo.Name = "GorroPasta"
	local base = Instance.new("Part")
	base.Shape = Enum.PartType.Cylinder
	base.Size = Vector3.new(1, 1.4, 1.4)
	base.Color = gorro.color
	base.Material = Enum.Material.SmoothPlastic
	base.Parent = modelo
	pegar(cabeza, base, CFrame.new(0, 0.95, 0) * CFrame.Angles(0, 0, math.pi / 2))
	local copa = Instance.new("Part")
	copa.Shape = Enum.PartType.Ball
	copa.Size = Vector3.new(1.9, 1.9, 1.9)
	copa.Color = gorro.color
	copa.Material = if gorroId == "corona" then Enum.Material.Neon else Enum.Material.SmoothPlastic
	copa.Parent = modelo
	pegar(cabeza, copa, CFrame.new(0, 1.75, 0))
	if gorroId == "arcoiris" then
		for i, color in Tema.Arcoiris do
			local punto = Instance.new("Part")
			punto.Shape = Enum.PartType.Ball
			punto.Size = Vector3.new(0.45, 0.45, 0.45)
			punto.Color = color
			punto.Parent = modelo
			local angulo = i / #Tema.Arcoiris * math.pi * 2
			pegar(cabeza, punto, CFrame.new(math.cos(angulo) * 0.75, 1.3, math.sin(angulo) * 0.75))
		end
	end
	modelo.Parent = personaje
end

function Personaje.aplicar(jugador: Player)
	local perfil = Datos.obtener(jugador)
	local personaje = jugador.Character
	if not perfil or not personaje then
		return
	end
	ponerGorro(personaje, perfil.equipado.gorro)
	-- Los clientes leen este atributo para dibujar las mascotas siguiendo al jugador.
	jugador:SetAttribute("Mascotas", table.concat(perfil.mascotasEquipadas, ","))
end

function Personaje.iniciar()
	local function vigilar(jugador: Player)
		jugador.CharacterAppearanceLoaded:Connect(function()
			Personaje.aplicar(jugador)
		end)
	end
	Players.PlayerAdded:Connect(vigilar)
	for _, j in Players:GetPlayers() do
		vigilar(j)
	end
	Datos.Cargado:Connect(function(jugador)
		Personaje.aplicar(jugador)
	end)
end

return Personaje
