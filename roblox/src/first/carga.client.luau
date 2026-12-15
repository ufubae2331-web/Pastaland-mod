-- Pantalla de carga: se muestra antes que nada mientras llega el mundo y tus datos.
-- Va en ReplicatedFirst, así que no puede usar los módulos de Shared (aún no han llegado).
local Players = game:GetService("Players")
local ReplicatedFirst = game:GetService("ReplicatedFirst")
local TweenService = game:GetService("TweenService")
local RunService = game:GetService("RunService")

local jugador = Players.LocalPlayer
local FUENTE = Enum.Font.FredokaOne
local COLORES = {
	Color3.fromRGB(255, 61, 87),
	Color3.fromRGB(255, 140, 26),
	Color3.fromRGB(255, 214, 51),
	Color3.fromRGB(122, 232, 52),
	Color3.fromRGB(34, 214, 214),
	Color3.fromRGB(150, 82, 255),
}
local CONSEJOS = {
	"💡 Sirve rápido: ¡los clientes contentos dejan más propina!",
	"💡 Toca AMASAR en el viaje: la masa fresca vale ×1.5",
	"💡 Si sois varios, ¡alguien tiene que conducir!",
	"💡 Los clientes 👑 VIP pagan ×5",
	"💡 Esquiva los conos y pasa por las zonas ⚡ turbo",
	"💡 Jugar con amigos da más monedas 🤝",
	"💡 Renace con ⭐ para ganar más para siempre",
}

local gui = Instance.new("ScreenGui")
gui.Name = "PantallaCarga"
gui.IgnoreGuiInset = true
gui.ResetOnSpawn = false
gui.DisplayOrder = 100

local fondo = Instance.new("Frame")
fondo.Size = UDim2.fromScale(1, 1)
fondo.BackgroundColor3 = Color3.fromRGB(255, 72, 170)
fondo.Parent = gui
local degradado = Instance.new("UIGradient")
degradado.Color = ColorSequence.new(Color3.fromRGB(255, 120, 200), Color3.fromRGB(150, 82, 255))
degradado.Rotation = 45
degradado.Parent = fondo

local function texto(props: { [string]: any }): TextLabel
	local t = Instance.new("TextLabel")
	t.BackgroundTransparency = 1
	t.Font = FUENTE
	t.TextScaled = true
	t.TextColor3 = Color3.new(1, 1, 1)
	for k, v in props do
		(t :: any)[k] = v
	end
	local borde = Instance.new("UIStroke")
	borde.Thickness = 4
	borde.Color = Color3.fromRGB(46, 22, 74)
	borde.Parent = t
	t.Parent = fondo
	return t
end

local plato = texto({
	Text = "🍝",
	AnchorPoint = Vector2.new(0.5, 0.5),
	Position = UDim2.fromScale(0.5, 0.33),
	Size = UDim2.fromScale(0.3, 0.25),
})
local titulo = texto({
	Text = "¡PASTA SOBRE RUEDAS!",
	AnchorPoint = Vector2.new(0.5, 0.5),
	Position = UDim2.fromScale(0.5, 0.55),
	Size = UDim2.fromScale(0.8, 0.12),
})
local arcoiris = Instance.new("UIGradient")
local puntos = {}
for i, c in COLORES do
	table.insert(puntos, ColorSequenceKeypoint.new((i - 1) / (#COLORES - 1), c))
end
arcoiris.Color = ColorSequence.new(puntos)
arcoiris.Parent = titulo
local estado = texto({
	Text = "Calentando el agua...",
	AnchorPoint = Vector2.new(0.5, 0.5),
	Position = UDim2.fromScale(0.5, 0.68),
	Size = UDim2.fromScale(0.6, 0.05),
})
local consejo = texto({
	Text = CONSEJOS[math.random(1, #CONSEJOS)],
	AnchorPoint = Vector2.new(0.5, 1),
	Position = UDim2.fromScale(0.5, 0.94),
	Size = UDim2.fromScale(0.8, 0.05),
})
-- Autocaravana que cruza la pantalla
local auto = texto({
	Text = "🚐💨",
	AnchorPoint = Vector2.new(0.5, 0.5),
	Position = UDim2.fromScale(-0.1, 0.8),
	Size = UDim2.fromScale(0.12, 0.08),
})

gui.Parent = jugador:WaitForChild("PlayerGui")
ReplicatedFirst:RemoveDefaultLoadingScreen()

local inicio = os.clock()
local animacion = RunService.RenderStepped:Connect(function()
	local t = os.clock() - inicio
	plato.Rotation = math.sin(t * 3) * 10
	plato.Size = UDim2.fromScale(0.3 + math.sin(t * 5) * 0.015, 0.25 + math.sin(t * 5) * 0.015)
	arcoiris.Offset = Vector2.new(math.sin(t * 1.5) * 0.3, 0)
	auto.Position = UDim2.fromScale(((t * 0.25) % 1.3) - 0.15, 0.8)
end)

local frases = { "Calentando el agua...", "Amasando la pasta...", "Llenando el depósito...", "Despertando a los clientes..." }
task.spawn(function()
	local i = 1
	while gui.Parent do
		task.wait(1.2)
		i = (i % #frases) + 1
		estado.Text = frases[i]
		if os.clock() - inicio > 4 then
			consejo.Text = CONSEJOS[math.random(1, #CONSEJOS)]
		end
	end
end)

-- Espera al mundo y a tus datos (con límite para no quedarse colgado).
if not game:IsLoaded() then
	game.Loaded:Wait()
end
local limite = os.clock() + 25
while jugador:GetAttribute("DatosListos") ~= true and os.clock() < limite do
	task.wait(0.2)
end
-- Un momento mínimo para que se vea el logo
while os.clock() - inicio < 2.5 do
	task.wait(0.1)
end

estado.Text = "¡A cocinar! 🍝"
task.wait(0.4)
local salida = TweenInfo.new(0.6, Enum.EasingStyle.Back, Enum.EasingDirection.In)
TweenService:Create(fondo, salida, { Position = UDim2.fromScale(0, -1.1) }):Play()
task.wait(0.7)
animacion:Disconnect()
gui:Destroy()
