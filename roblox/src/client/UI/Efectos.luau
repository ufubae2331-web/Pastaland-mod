-- Avisos en pantalla, números flotantes, confeti y temblor de cámara.
local ReplicatedStorage = game:GetService("ReplicatedStorage")
local TweenService = game:GetService("TweenService")
local RunService = game:GetService("RunService")

local Shared = ReplicatedStorage:WaitForChild("Shared")
local Tema = require(Shared.Tema)
local Remotos = require(Shared.Remotos)
local Kit = require(script.Parent.Kit)

local C = Tema.Colores
local Efectos = {}

local _, raiz = Kit.pantalla("Efectos", 50)
local columnaAvisos = Kit.nuevo("Frame", {
	BackgroundTransparency = 1,
	AnchorPoint = Vector2.new(0.5, 0),
	Position = UDim2.new(0.5, 0, 0, 150),
	Size = UDim2.fromOffset(700, 300),
	Parent = raiz,
})
Kit.lista(columnaAvisos, 8, false, true)

function Efectos.aviso(texto: string, color: Color3?)
	local caja = Kit.nuevo("Frame", {
		BackgroundColor3 = color or C.Morado,
		Size = UDim2.fromOffset(600, 54),
		Parent = columnaAvisos,
	})
	Kit.esquinas(caja, 27)
	Kit.borde(caja, 4)
	Kit.degradado(caja, Color3.new(1, 1, 1), Color3.fromRGB(210, 210, 210))
	Kit.texto({ Text = texto, Size = UDim2.fromScale(1, 1), Parent = caja }).TextWrapped = true
	Kit.margen(caja, 8)
	Kit.pop(caja)
	-- Como mucho 4 avisos a la vez
	local avisos = {}
	for _, h in columnaAvisos:GetChildren() do
		if h:IsA("Frame") then
			table.insert(avisos, h)
		end
	end
	if #avisos > 4 then
		avisos[1]:Destroy()
	end
	task.delay(3, function()
		if caja.Parent then
			TweenService:Create(caja, TweenInfo.new(0.3), { BackgroundTransparency = 1 }):Play()
			task.wait(0.3)
			caja:Destroy()
		end
	end)
end

function Efectos.flotante(posicion: Vector3, texto: string, color: Color3?)
	local ancla = Instance.new("Part")
	ancla.Anchored = true
	ancla.CanCollide = false
	ancla.CanQuery = false
	ancla.Transparency = 1
	ancla.Size = Vector3.one
	ancla.Position = posicion
	ancla.Parent = workspace
	local cartel = Kit.nuevo("BillboardGui", {
		Size = UDim2.fromOffset(240, 60),
		AlwaysOnTop = true,
		LightInfluence = 0,
		Parent = ancla,
	})
	local etiqueta = Kit.texto({
		Text = texto,
		TextColor3 = color or C.Amarillo,
		Size = UDim2.fromScale(1, 1),
		GrosorBorde = 4,
		Parent = cartel,
	})
	Kit.pop(etiqueta, 0.3)
	TweenService:Create(ancla, TweenInfo.new(1.3, Enum.EasingStyle.Quad, Enum.EasingDirection.Out), {
		Position = posicion + Vector3.new(0, 6, 0),
	}):Play()
	task.delay(0.9, function()
		TweenService:Create(etiqueta, TweenInfo.new(0.4), { TextTransparency = 1 }):Play()
	end)
	task.delay(1.3, function()
		ancla:Destroy()
	end)
end

-- Texto que sale de un punto de la pantalla (por ejemplo al pulsar un botón).
function Efectos.saltito(desde: GuiObject, texto: string, color: Color3?)
	local pos = desde.AbsolutePosition + desde.AbsoluteSize / 2
	local escala = raiz:FindFirstChildOfClass("UIScale")
	local s = if escala then escala.Scale else 1
	local etiqueta = Kit.texto({
		Text = texto,
		TextColor3 = color or C.Amarillo,
		AnchorPoint = Vector2.new(0.5, 0.5),
		Position = UDim2.fromOffset(pos.X / s + math.random(-50, 50), pos.Y / s - 40),
		Size = UDim2.fromOffset(120, 40),
		Parent = raiz,
	})
	TweenService:Create(etiqueta, TweenInfo.new(0.7, Enum.EasingStyle.Quad, Enum.EasingDirection.Out), {
		Position = etiqueta.Position - UDim2.fromOffset(0, 90),
		TextTransparency = 1,
	}):Play()
	task.delay(0.7, function()
		etiqueta:Destroy()
	end)
end

function Efectos.confeti()
	local ancho = raiz.AbsoluteSize.X
	local escala = raiz:FindFirstChildOfClass("UIScale")
	local s = if escala then escala.Scale else 1
	for _ = 1, 70 do
		local trozo = Kit.nuevo("Frame", {
			BackgroundColor3 = Tema.colorAleatorio(),
			BorderSizePixel = 0,
			Size = UDim2.fromOffset(math.random(10, 18), math.random(14, 24)),
			Position = UDim2.fromOffset(math.random(0, math.floor(ancho / s)), -30),
			Rotation = math.random(0, 360),
			Parent = raiz,
		})
		local duracion = math.random(18, 32) / 10
		TweenService:Create(trozo, TweenInfo.new(duracion, Enum.EasingStyle.Quad, Enum.EasingDirection.In), {
			Position = trozo.Position + UDim2.new(0, math.random(-150, 150), 1, 60),
			Rotation = trozo.Rotation + math.random(-540, 540),
		}):Play()
		task.delay(duracion, function()
			trozo:Destroy()
		end)
	end
end

function Efectos.temblor()
	local camara = workspace.CurrentCamera
	local fin = os.clock() + 0.35
	local conexion
	conexion = RunService.RenderStepped:Connect(function()
		if os.clock() > fin then
			conexion:Disconnect()
			return
		end
		camara.CFrame *= CFrame.new(math.random(-10, 10) / 40, math.random(-10, 10) / 40, 0)
	end)
end

function Efectos.iniciar()
	Remotos.evento("Efecto").OnClientEvent:Connect(function(datos)
		if type(datos) ~= "table" then
			return
		end
		if datos.tipo == "aviso" then
			Efectos.aviso(datos.texto, datos.color)
		elseif datos.tipo == "flotante" then
			Efectos.flotante(datos.posicion, datos.texto, datos.color)
		elseif datos.tipo == "confeti" then
			Efectos.confeti()
		elseif datos.tipo == "temblor" then
			Efectos.temblor()
		end
	end)
end

return Efectos
