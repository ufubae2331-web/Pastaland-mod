-- Tabla de los mejores chefs (de todos los servidores) en un cartel del lobby.
local DataStoreService = game:GetService("DataStoreService")
local Players = game:GetService("Players")
local ReplicatedStorage = game:GetService("ReplicatedStorage")

local Shared = ReplicatedStorage:WaitForChild("Shared")
local Config = require(Shared.Config)
local Tema = require(Shared.Tema)
local Formato = require(Shared.Formato)
local Datos = require(script.Parent.Datos)
local Piezas = require(script.Parent.Mundo.Piezas)

local Clasificacion = {}

local INTERVALO = 90
local MEDALLAS = { "🥇", "🥈", "🥉" }

function Clasificacion.iniciar()
	local tabla: OrderedDataStore? = nil
	pcall(function()
		tabla = DataStoreService:GetOrderedDataStore(Config.DATASTORE .. "_ranking")
	end)

	-- Cartel en el lobby
	local cartel = Piezas.parte(workspace:WaitForChild("Lobby"), {
		Name = "CartelRanking",
		Size = Vector3.new(30, 36, 2),
		CFrame = CFrame.new(70, 19, 40) * CFrame.Angles(0, math.rad(-120), 0),
		Color = Tema.Colores.Morado,
	})
	local gui = Instance.new("SurfaceGui")
	gui.Face = Enum.NormalId.Front
	gui.SizingMode = Enum.SurfaceGuiSizingMode.PixelsPerStud
	gui.PixelsPerStud = 25
	gui.LightInfluence = 0
	gui.Parent = cartel
	local lista = Instance.new("TextLabel")
	lista.Size = UDim2.fromScale(1, 1)
	lista.BackgroundTransparency = 1
	lista.TextScaled = true
	lista.Font = Tema.Fuente
	lista.TextColor3 = Tema.Colores.Blanco
	lista.TextYAlignment = Enum.TextYAlignment.Top
	lista.Text = "🏆 MEJORES CHEFS\n\n⏳ Cargando..."
	lista.Parent = gui
	local borde = Instance.new("UIStroke")
	borde.Thickness = 3
	borde.Color = Tema.Colores.Oscuro
	borde.Parent = lista
	local margen = Instance.new("UIPadding")
	margen.PaddingTop = UDim.new(0.03, 0)
	margen.PaddingLeft = UDim.new(0.05, 0)
	margen.PaddingRight = UDim.new(0.05, 0)
	margen.Parent = lista

	task.spawn(function()
		while true do
			if not tabla then
				lista.Text = "🏆 MEJORES CHEFS\n\nSe verá cuando publiques el juego"
			else
				-- Sube a los jugadores de este servidor y lee el top 10
				for _, j in Players:GetPlayers() do
					local perfil = Datos.obtener(j)
					if perfil then
						pcall(function()
							(tabla :: OrderedDataStore):SetAsync(tostring(j.UserId), math.floor(perfil.totalGanado))
						end)
					end
				end
				local ok, pagina = pcall(function()
					return (tabla :: OrderedDataStore):GetSortedAsync(false, 10):GetCurrentPage()
				end)
				if ok then
					local lineas = { "🏆 MEJORES CHEFS", "" }
					for i, entrada in pagina do
						local nombre = "Chef " .. entrada.key
						pcall(function()
							nombre = Players:GetNameFromUserIdAsync(tonumber(entrada.key) :: number)
						end)
						table.insert(lineas, `{MEDALLAS[i] or (i .. ".")} {nombre}  🪙 {Formato.numero(entrada.value)}`)
					end
					if #pagina == 0 then
						table.insert(lineas, "¡Aún nadie! Sé el primero 🍝")
					end
					lista.Text = table.concat(lineas, "\n")
				else
					lista.Text = "🏆 MEJORES CHEFS\n\nSe verá cuando publiques el juego"
				end
			end
			task.wait(INTERVALO)
		end
	end)
end

return Clasificacion
