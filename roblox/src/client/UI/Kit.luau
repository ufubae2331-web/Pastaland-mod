-- Piezas de interfaz reutilizables: colores vivos, bordes gruesos y animaciones con rebote.
local TweenService = game:GetService("TweenService")
local Players = game:GetService("Players")
local ReplicatedStorage = game:GetService("ReplicatedStorage")

local Tema = require(ReplicatedStorage:WaitForChild("Shared").Tema)
local C = Tema.Colores

local Kit = {}

-- Resolución de diseño: todo se dibuja como si la pantalla midiera esto y se escala.
local ANCHO, ALTO = 1280, 720

function Kit.nuevo(clase: string, props: { [string]: any }?, hijos: { Instance }?): any
	local obj = Instance.new(clase)
	if props then
		for k, v in props do
			if k ~= "Parent" then
				(obj :: any)[k] = v
			end
		end
	end
	if hijos then
		for _, h in hijos do
			h.Parent = obj
		end
	end
	if props and props.Parent then
		obj.Parent = props.Parent
	end
	return obj
end

function Kit.esquinas(obj: Instance, radio: number?)
	Kit.nuevo("UICorner", { CornerRadius = UDim.new(0, radio or 16), Parent = obj })
end

function Kit.borde(obj: Instance, grosor: number?, color: Color3?): UIStroke
	return Kit.nuevo("UIStroke", {
		Thickness = grosor or 4,
		Color = color or C.Oscuro,
		ApplyStrokeMode = if obj:IsA("TextLabel") or obj:IsA("TextBox")
			then Enum.ApplyStrokeMode.Contextual
			else Enum.ApplyStrokeMode.Border,
		Parent = obj,
	})
end

function Kit.degradado(obj: Instance, arriba: Color3, abajo: Color3)
	Kit.nuevo("UIGradient", {
		Color = ColorSequence.new(arriba, abajo),
		Rotation = 90,
		Parent = obj,
	})
end

function Kit.margen(obj: Instance, px: number)
	Kit.nuevo("UIPadding", {
		PaddingLeft = UDim.new(0, px),
		PaddingRight = UDim.new(0, px),
		PaddingTop = UDim.new(0, px),
		PaddingBottom = UDim.new(0, px),
		Parent = obj,
	})
end

function Kit.lista(obj: Instance, separacion: number?, horizontal: boolean?, centrado: boolean?): UIListLayout
	return Kit.nuevo("UIListLayout", {
		Padding = UDim.new(0, separacion or 8),
		FillDirection = if horizontal then Enum.FillDirection.Horizontal else Enum.FillDirection.Vertical,
		HorizontalAlignment = if centrado then Enum.HorizontalAlignment.Center else Enum.HorizontalAlignment.Left,
		VerticalAlignment = if centrado and horizontal then Enum.VerticalAlignment.Center else Enum.VerticalAlignment.Top,
		SortOrder = Enum.SortOrder.LayoutOrder,
		Parent = obj,
	})
end

function Kit.texto(props: { [string]: any }): TextLabel
	local t = Kit.nuevo("TextLabel", {
		BackgroundTransparency = 1,
		Font = Tema.Fuente,
		TextScaled = true,
		TextColor3 = C.Blanco,
	})
	for k, v in props do
		if k ~= "ConBorde" and k ~= "GrosorBorde" and k ~= "Parent" then
			(t :: any)[k] = v
		end
	end
	if props.Parent then
		t.Parent = props.Parent
	end
	if props.ConBorde ~= false then
		Kit.borde(t, props.GrosorBorde or 3)
	end
	return t
end

-- Panel crema con borde grueso y sombra.
function Kit.panel(props: { [string]: any }): Frame
	local f = Kit.nuevo("Frame", {
		BackgroundColor3 = C.Crema,
		BorderSizePixel = 0,
	})
	for k, v in props do
		if k ~= "Parent" then
			(f :: any)[k] = v
		end
	end
	f.Parent = props.Parent
	Kit.esquinas(f, 24)
	Kit.borde(f, 5)
	return f
end

-- Botón grande y redondo que crece al pasar por encima y rebota al pulsarlo.
function Kit.boton(texto: string, color: Color3, alPulsar: (() -> ())?, props: { [string]: any }?): TextButton
	local b = Kit.nuevo("TextButton", {
		Text = texto,
		Font = Tema.Fuente,
		TextScaled = true,
		TextColor3 = C.Blanco,
		BackgroundColor3 = color,
		AutoButtonColor = false,
		BorderSizePixel = 0,
	})
	if props then
		for k, v in props do
			if k ~= "Parent" then
				(b :: any)[k] = v
			end
		end
		b.Parent = props.Parent
	end
	Kit.esquinas(b, 18)
	-- Un borde para la forma del botón y otro para el contorno del texto.
	Kit.nuevo("UIStroke", {
		Thickness = 4,
		Color = C.Oscuro,
		ApplyStrokeMode = Enum.ApplyStrokeMode.Border,
		Parent = b,
	})
	Kit.nuevo("UIStroke", { Thickness = 2.5, Color = C.Oscuro, Parent = b })
	Kit.nuevo("UIGradient", {
		Color = ColorSequence.new(Color3.new(1, 1, 1), Color3.fromRGB(200, 200, 200)),
		Rotation = 90,
		Parent = b,
	})
	Kit.margen(b, 6)
	local escala = Kit.nuevo("UIScale", { Parent = b })
	local suave = TweenInfo.new(0.15, Enum.EasingStyle.Quad)
	b.MouseEnter:Connect(function()
		TweenService:Create(escala, suave, { Scale = 1.06 }):Play()
	end)
	b.MouseLeave:Connect(function()
		TweenService:Create(escala, suave, { Scale = 1 }):Play()
	end)
	b.MouseButton1Down:Connect(function()
		TweenService:Create(escala, TweenInfo.new(0.08), { Scale = 0.9 }):Play()
	end)
	b.Activated:Connect(function()
		require(script.Parent.Parent.Sonidos).tocar("clic")
		TweenService:Create(escala, TweenInfo.new(0.35, Enum.EasingStyle.Back, Enum.EasingDirection.Out), { Scale = 1 }):Play()
		if alPulsar then
			alPulsar()
		end
	end)
	return b
end

-- Aparece "saltando" desde pequeño.
function Kit.pop(obj: GuiObject, desde: number?)
	local escala = obj:FindFirstChildOfClass("UIScale") or Kit.nuevo("UIScale", { Parent = obj })
	escala.Scale = desde or 0.5
	TweenService:Create(escala, TweenInfo.new(0.45, Enum.EasingStyle.Back, Enum.EasingDirection.Out), { Scale = 1 }):Play()
end

function Kit.latido(obj: GuiObject)
	local escala = obj:FindFirstChildOfClass("UIScale") or Kit.nuevo("UIScale", { Parent = obj })
	TweenService:Create(escala, TweenInfo.new(0.6, Enum.EasingStyle.Sine, Enum.EasingDirection.InOut, -1, true), { Scale = 1.08 }):Play()
end

-- Crea un ScreenGui y un marco raíz que escala la resolución de diseño a la pantalla real.
function Kit.pantalla(nombre: string, orden: number?): (ScreenGui, Frame)
	local jugador = Players.LocalPlayer
	local gui = Kit.nuevo("ScreenGui", {
		Name = nombre,
		ResetOnSpawn = false,
		IgnoreGuiInset = true,
		DisplayOrder = orden or 0,
		ZIndexBehavior = Enum.ZIndexBehavior.Sibling,
		Parent = jugador:WaitForChild("PlayerGui"),
	})
	local raiz = Kit.nuevo("Frame", { Name = "Raiz", BackgroundTransparency = 1, Parent = gui })
	local escala = Kit.nuevo("UIScale", { Parent = raiz })
	local function ajustar()
		local camara = workspace.CurrentCamera
		if not camara then
			return
		end
		local tam = camara.ViewportSize
		local s = math.clamp(math.min(tam.X / ANCHO, tam.Y / ALTO), 0.45, 1.6)
		escala.Scale = s
		raiz.Size = UDim2.fromOffset(tam.X / s, tam.Y / s)
	end
	ajustar()
	workspace:GetPropertyChangedSignal("CurrentCamera"):Connect(ajustar)
	if workspace.CurrentCamera then
		workspace.CurrentCamera:GetPropertyChangedSignal("ViewportSize"):Connect(ajustar)
	end
	return gui, raiz
end

function Kit.limpiar(obj: Instance)
	for _, h in obj:GetChildren() do
		if h:IsA("GuiObject") then
			h:Destroy()
		end
	end
end

return Kit
