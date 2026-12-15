-- Dibuja las mascotas equipadas de cada jugador flotando a su alrededor (solo visual).
local Players = game:GetService("Players")
local ReplicatedStorage = game:GetService("ReplicatedStorage")
local RunService = game:GetService("RunService")

local Shared = ReplicatedStorage:WaitForChild("Shared")
local Mascotas = require(Shared.Mascotas)
local Tema = require(Shared.Tema)

local MascotasVisual = {}

type Flotante = { parte: Part, indice: number }
local porJugador: { [Player]: { Flotante } } = {}

local carpeta = Instance.new("Folder")
carpeta.Name = "MascotasLocales"
carpeta.Parent = workspace

local function crear(id: string, indice: number): Flotante?
	local datos = Mascotas.porId[id]
	if not datos then
		return nil
	end
	local rareza = Mascotas.rarezas[datos.rareza]
	local parte = Instance.new("Part")
	parte.Name = "Mascota_" .. id
	parte.Shape = Enum.PartType.Ball
	parte.Size = Vector3.new(1.6, 1.6, 1.6)
	parte.Anchored = true
	parte.CanCollide = false
	parte.CanQuery = false
	parte.CastShadow = false
	parte.Transparency = 1
	parte.Parent = carpeta
	local gui = Instance.new("BillboardGui")
	gui.Size = UDim2.fromScale(3, 3)
	gui.LightInfluence = 0
	gui.MaxDistance = 80
	gui.Parent = parte
	local cara = Instance.new("TextLabel")
	cara.BackgroundTransparency = 1
	cara.Size = UDim2.fromScale(1, 1)
	cara.TextScaled = true
	cara.Font = Tema.Fuente
	cara.Text = datos.emoji
	cara.Parent = gui
	if datos.rareza ~= "comun" then
		local brillo = Instance.new("PointLight")
		brillo.Color = rareza.color
		brillo.Range = 6
		brillo.Brightness = 1.5
		brillo.Parent = parte
	end
	return { parte = parte, indice = indice }
end

local function actualizar(jugador: Player)
	for _, f in porJugador[jugador] or {} do
		f.parte:Destroy()
	end
	local lista = {}
	local texto = jugador:GetAttribute("Mascotas")
	if type(texto) == "string" and texto ~= "" then
		for i, id in string.split(texto, ",") do
			local f = crear(id, i)
			if f then
				table.insert(lista, f)
			end
		end
	end
	porJugador[jugador] = lista
end

function MascotasVisual.iniciar()
	local function vigilar(jugador: Player)
		actualizar(jugador)
		jugador:GetAttributeChangedSignal("Mascotas"):Connect(function()
			actualizar(jugador)
		end)
	end
	Players.PlayerAdded:Connect(vigilar)
	for _, j in Players:GetPlayers() do
		vigilar(j)
	end
	Players.PlayerRemoving:Connect(function(j)
		for _, f in porJugador[j] or {} do
			f.parte:Destroy()
		end
		porJugador[j] = nil
	end)
	RunService.RenderStepped:Connect(function(dt)
		local t = os.clock()
		for jugador, lista in porJugador do
			local personaje = jugador.Character
			local raiz = personaje and personaje:FindFirstChild("HumanoidRootPart") :: BasePart?
			for _, f in lista do
				if raiz then
					-- Detrás del jugador, en abanico, dando saltitos
					local lado = (f.indice - (#lista + 1) / 2) * 3
					local salto = math.abs(math.sin(t * 4 + f.indice)) * 1.2
					local destino = (raiz.CFrame * CFrame.new(lado, 1 + salto, 4)).Position
					f.parte.Position = f.parte.Position:Lerp(destino, math.min(1, dt * 8))
				end
			end
		end
	end)
end

return MascotasVisual
